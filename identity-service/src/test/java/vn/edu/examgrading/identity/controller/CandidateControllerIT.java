package vn.edu.examgrading.identity.controller;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * G4 IT: single-candidate CRUD against the real compose PostgreSQL
 * (identity_it on localhost:5431). Flyway rebuilds the schema from scratch on
 * every run — same convention as InternalGradingControllerIT.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CandidateControllerIT {

    private JdbcTemplate jdbc;
    private CandidateController controller;
    private final UUID examId = UUID.randomUUID();

    private static String dbPassword() {
        String pw = System.getenv("POSTGRES_PASSWORD");
        if (pw != null && !pw.isBlank()) return pw;
        try {
            Path env = Path.of("..", ".env");
            if (Files.exists(env)) {
                for (String line : Files.readAllLines(env)) {
                    if (line.startsWith("POSTGRES_PASSWORD=")) {
                        return line.substring(line.indexOf('=') + 1).trim();
                    }
                }
            }
        } catch (Exception ignored) { }
        return "change-me";
    }

    @BeforeAll
    void migrate() {
        // Windows JVM default "Asia/Saigon" is not a valid PostgreSQL timezone name;
        // pgjdbc sends it in the startup packet and the server rejects the connection.
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"));
        String url = System.getenv().getOrDefault("IT_DB_URL",
            "jdbc:postgresql://localhost:5431/identity_it");
        String user = System.getenv().getOrDefault("IT_DB_USER", "exam_grading");
        String password = System.getenv().getOrDefault("IT_DB_PASSWORD", dbPassword());

        DriverManagerDataSource admin = new DriverManagerDataSource();
        admin.setDriverClassName("org.postgresql.Driver");
        admin.setUrl(url);
        admin.setUsername(user);
        admin.setPassword(password);
        JdbcTemplate reset = new JdbcTemplate(admin);
        reset.update("drop schema public cascade");
        reset.update("create schema public");

        Flyway.configure()
            .dataSource(url, user, password)
            .locations("classpath:db/migration")
            .load()
            .migrate();

        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("org.postgresql.Driver");
        ds.setUrl(url);
        ds.setUsername(user);
        ds.setPassword(password);
        jdbc = new JdbcTemplate(ds);
        controller = new CandidateController(jdbc);
    }

    @BeforeEach
    void clean() {
        jdbc.update("delete from submission_binding where exam_id=?", examId);
        jdbc.update("delete from candidate where exam_id=?", examId);
    }

    private UUID addCandidate(String number, String name) {
        Map<String, Object> created = controller.add(examId,
            Map.of("candidateNumber", number, "fullName", name, "className", "K66"));
        return (UUID) created.get("candidateId");
    }

    @Test
    void add_persistsRow_andDuplicateThrows409() {
        UUID id = addCandidate("001", "Nguyen Van A");
        assertNotNull(jdbc.queryForObject(
            "select count(*) from candidate where candidate_id=?", Integer.class, id));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.add(examId, Map.of("candidateNumber", "001", "fullName", "B")));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("DUPLICATE_CANDIDATE_NUMBER", ex.getReason());
        assertEquals(1, jdbc.queryForObject(
            "select count(*) from candidate where exam_id=?", Integer.class, examId));
    }

    @Test
    void update_mergesFieldsAndRejectsForeignExam() {
        UUID id = addCandidate("010", "Tran Van B");
        Map<String, Object> updated = controller.update(examId, id,
            Map.of("fullName", "Tran Van B Updated", "className", "K67"));
        assertEquals("Tran Van B Updated", updated.get("fullName"));
        assertEquals("K67", updated.get("className"));
        assertEquals("010", updated.get("candidateNumber")); // unchanged

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.update(UUID.randomUUID(), id, Map.of("fullName", "X")));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("CANDIDATE_NOT_FOUND", ex.getReason());
    }

    @Test
    void update_duplicateNumber_throws409() {
        addCandidate("020", "A");
        UUID second = addCandidate("021", "B");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.update(examId, second, Map.of("candidateNumber", "020")));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("DUPLICATE_CANDIDATE_NUMBER", ex.getReason());
    }

    @Test
    void remove_withoutBinding_deletesRow() {
        UUID id = addCandidate("030", "C");
        Map<String, Object> result = controller.remove(examId, id);
        assertEquals(true, result.get("deleted"));
        assertEquals(0, jdbc.queryForObject(
            "select count(*) from candidate where candidate_id=?", Integer.class, id));
    }

    @Test
    void remove_withActiveBinding_throws409_andRowSurvives() {
        UUID id = addCandidate("040", "D");
        jdbc.update("insert into submission_binding(exam_id,submission_id,candidate_id,status) values(?,?,?,'ACTIVE')",
            examId, UUID.randomUUID(), id);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.remove(examId, id));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("CANDIDATE_HAS_SUBMISSION", ex.getReason());
        assertEquals(1, jdbc.queryForObject(
            "select count(*) from candidate where candidate_id=?", Integer.class, id));
    }

    @Test
    void remove_withReleasedBinding_stillBlocked() {
        UUID id = addCandidate("050", "E");
        jdbc.update("insert into submission_binding(exam_id,submission_id,candidate_id,status,released_at) values(?,?,?,'RELEASED',now())",
            examId, UUID.randomUUID(), id);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.remove(examId, id));
        assertEquals("CANDIDATE_HAS_SUBMISSION", ex.getReason());
    }

    @Test
    void remove_missingCandidate_throws404() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.remove(examId, UUID.randomUUID()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void add_missingFields_throwsIllegalArgument() {
        // required() throws IllegalArgumentException; IdentityExceptionHandler maps it to 400 at the web layer.
        assertThrows(IllegalArgumentException.class,
            () -> controller.add(examId, Map.of("candidateNumber", "060")));
    }
}

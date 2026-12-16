package vn.edu.examgrading.submission.repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persistence boundary for office-managed paper templates. */
@Repository
public class PaperTemplateManagementRepository {
    private final JdbcTemplate jdbc;

    public PaperTemplateManagementRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> findActive() {
        return jdbc.queryForList("""
            select template_id as "templateId", name, description, page_width as "pageWidth", page_height as "pageHeight",
                   case jsonb_typeof(mask) when 'array' then jsonb_array_length(mask)
                        else coalesce((mask->>'maskCount')::integer, 1) end as "maskCount",
                   active, created_at as "createdAt"
            from paper_template where active=true order by created_at desc
            """);
    }

    public void insert(UUID id, String name, String description, double width, double height,
            String maskJson, byte[] sourcePdf, String sourceFileName) {
        jdbc.update("""
            insert into paper_template(template_id,name,description,page_width,page_height,mask,source_pdf,source_file_name,active)
            values(?,?,?,?,?,cast(? as jsonb),?,?,true)
            """, id, name, description, width, height, maskJson, sourcePdf, sourceFileName);
    }

    public Map<String, Object> findSummary(UUID id) {
        return jdbc.queryForMap("""
            select template_id as "templateId", name, description, page_width as "pageWidth", page_height as "pageHeight",
                   (mask->>'maskCount')::integer as "maskCount", active, created_at as "createdAt"
            from paper_template where template_id=?
            """, id);
    }

    public int deleteUnused(UUID id) {
        return jdbc.update("delete from paper_template where template_id=? and not exists (select 1 from submission where template_id=paper_template.template_id)", id);
    }
}

package vn.edu.examgrading.examgrading.repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Owns every SQL operation for the exam aggregate. */
@Repository
public class JdbcExamRepository {
    private static final String EXAM_PROJECTION = "exam_id as \"examId\",exam_code as \"examCode\",name,subject,exam_time as \"examTime\",grade_level as \"gradeLevel\",template_id as \"templateId\",scale,cross_grading_enabled as \"crossGradingEnabled\",grader_count as \"graderCount\",difference_threshold as \"differenceThreshold\",status";
    private final JdbcTemplate jdbc;

    public JdbcExamRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> findAll() {
        return jdbc.queryForList("select " + EXAM_PROJECTION + " from exam order by created_at desc");
    }

    public Map<String, Object> findById(UUID examId) {
        return jdbc.queryForMap("select " + EXAM_PROJECTION + " from exam where exam_id=?", examId);
    }

    public void insert(UUID id, String code, String name, String subject, OffsetDateTime examTime, String gradeLevel,
            UUID templateId, BigDecimal scale, boolean crossGradingEnabled, int graderCount,
            BigDecimal differenceThreshold) {
        jdbc.update(
                "insert into exam(exam_id,exam_code,name,subject,exam_time,grade_level,template_id,scale,cross_grading_enabled,grader_count,difference_threshold,status) values (?,?,?,?,?,?,?,?,?,?,?, 'DRAFT')",
                id, code, name, subject, examTime, gradeLevel, templateId, scale, crossGradingEnabled, graderCount,
                differenceThreshold);
    }

    public boolean setTemplate(UUID examId, UUID templateId) {
        return jdbc.update("update exam set template_id=?,updated_at=now() where exam_id=?", templateId, examId) == 1;
    }

    public List<Map<String, Object>> findQuestions(UUID examId) {
        return jdbc.queryForList(
                "select question_id as \"questionId\",parent_question_id as \"parentQuestionId\",item_code as \"itemCode\",order_no as \"orderNo\",content,max_score as \"maxScore\",required from exam_question where exam_id=? order by order_no",
                examId);
    }

    public void insertQuestion(UUID id, UUID examId, UUID parentQuestionId, String itemCode, int orderNo,
            String content, BigDecimal maxScore, boolean required) {
        jdbc.update(
                "insert into exam_question(question_id,exam_id,parent_question_id,item_code,order_no,content,max_score,required) values(?,?,?,?,?,?,?,?)",
                id, examId, parentQuestionId, itemCode, orderNo, content, maxScore, required);
    }

    public boolean questionBelongsToExam(UUID questionId, UUID examId) {
        return Boolean.TRUE.equals(
                jdbc.queryForObject("select exists(select 1 from exam_question where question_id=? and exam_id=?)",
                        Boolean.class, questionId, examId));
    }

    public void deleteQuestions(UUID examId) {
        jdbc.update("delete from exam_question where exam_id=?", examId);
    }

    public void updateQuestionMaxScore(UUID questionId, BigDecimal maxScore) {
        jdbc.update("update exam_question set max_score=? where question_id=?", maxScore, questionId);
    }

    public void updateScale(UUID examId, BigDecimal scale) {
        jdbc.update("update exam set scale=?, updated_at=now() where exam_id=?", scale, examId);
    }

    public int assignmentCount(UUID examId) {
        return jdbc.queryForObject("select count(*) from grading_assignment where exam_id=?", Integer.class, examId);
    }

    public List<Map<String, Object>> findVariants(UUID examId) {
        return jdbc.queryForList("select v.variant_id as \"variantId\",v.variant_code as \"variantCode\",v.version,v.total_score as \"totalScore\",r.file_name as \"rubricFileName\",v.created_at as \"createdAt\",v.superseded_at as \"supersededAt\" from exam_variant v join rubric r on r.rubric_id=v.rubric_id where v.exam_id=? order by v.variant_code,v.version desc", examId);
    }
    public Map<String,Object> findVariant(UUID examId, UUID variantId) {
        return jdbc.queryForMap("select v.variant_id as \"variantId\",v.variant_code as \"variantCode\",v.version,v.total_score as \"totalScore\",r.file_name as \"rubricFileName\",r.object_key as \"rubricObjectKey\",v.superseded_at as \"supersededAt\" from exam_variant v join rubric r on r.rubric_id=v.rubric_id where v.exam_id=? and v.variant_id=?", examId, variantId);
    }
    public void supersedeCurrentVariant(UUID examId, String code) {
        jdbc.update("update rubric set status='SUPERSEDED' where rubric_id in (select rubric_id from exam_variant where exam_id=? and variant_code=? and superseded_at is null)", examId, code);
        jdbc.update("update exam_variant set superseded_at=now() where exam_id=? and variant_code=? and superseded_at is null", examId, code);
    }
    public int nextVariantVersion(UUID examId, String code) {
        Integer value=jdbc.queryForObject("select coalesce(max(version),0)+1 from exam_variant where exam_id=? and variant_code=?", Integer.class, examId, code); return value == null ? 1 : value;
    }
    public void insertVariant(UUID id, UUID examId, String code, int version, BigDecimal total, UUID rubricId) {
        jdbc.update("insert into exam_variant(variant_id,exam_id,variant_code,version,total_score,rubric_id) values(?,?,?,?,?,?)", id,examId,code,version,total,rubricId);
    }
    public void insertVariantRubric(UUID rubricId, UUID examId, int version, String fileName, long fileSize, String objectKey) {
        jdbc.update("insert into rubric(rubric_id,exam_id,content,status,version,file_name,file_size_bytes,content_type,object_key) values(?,?,cast('{\"type\":\"EXAM_VARIANT\"}' as jsonb),'ACTIVE',?,?,?,'application/pdf',?)", rubricId,examId,version,fileName,fileSize,objectKey);
    }
    public void attachRubricToVariant(UUID rubricId, UUID variantId) {
        jdbc.update("update rubric set variant_id=? where rubric_id=?", variantId, rubricId);
    }
    public void insertVariantQuestion(UUID id, UUID variantId, UUID parentId, int questionNo, String child, String code, BigDecimal maxScore, int orderNo) {
        jdbc.update("insert into exam_variant_question(variant_question_id,variant_id,parent_question_id,question_no,child_question,item_code,max_score,order_no) values(?,?,?,?,?,?,?,?)",id,variantId,parentId,questionNo,child,code,maxScore,orderNo);
    }
    public Map<String, Object> findCurrentVariant(UUID examId, String code) {
        return jdbc.queryForMap("select v.variant_id as \"variantId\",v.variant_code as \"variantCode\",v.total_score as \"totalScore\",r.file_name as \"rubricFileName\",r.object_key as \"rubricObjectKey\" from exam_variant v join rubric r on r.rubric_id=v.rubric_id where v.exam_id=? and v.variant_code=? and v.superseded_at is null",examId,code);
    }
    public List<Map<String,Object>> findVariantQuestions(UUID variantId) {
        return jdbc.queryForList("select variant_question_id as \"questionId\",parent_question_id as \"parentQuestionId\",item_code as \"itemCode\",order_no as \"orderNo\",max_score as \"maxScore\",question_no as \"questionNo\",child_question as \"childQuestion\" from exam_variant_question where variant_id=? order by order_no",variantId);
    }

    public void insertRubric(UUID id, UUID examId, String content) {
        jdbc.update("insert into rubric(rubric_id,exam_id,content) values(?,?,cast(? as jsonb))", id, examId, content);
    }

    public void insertRubricUpload(UUID id, UUID examId, String fileName, long fileSizeBytes, String contentType,
            String objectKey, OffsetDateTime expiresAt) {
        jdbc.update(
                "insert into rubric(rubric_id,exam_id,content,status,file_name,file_size_bytes,content_type,object_key,upload_expires_at) values(?,?,cast('{}' as jsonb),'UPLOADING',?,?,?,?,?)",
                id, examId, fileName, fileSizeBytes, contentType, objectKey, expiresAt);
    }

    public boolean completeRubricUpload(UUID rubricId, UUID examId) {
        return jdbc.update(
                "update rubric set status='DRAFT',upload_expires_at=null where rubric_id=? and exam_id=? and status='UPLOADING'",
                rubricId, examId) == 1;
    }

    public Map<String, Object> findRubric(UUID rubricId, UUID examId) {
        return jdbc.queryForMap(
                "select rubric_id as \"rubricId\",exam_id as \"examId\",status,file_name as \"fileName\",file_size_bytes as \"fileSizeBytes\",content_type as \"contentType\",object_key as \"objectKey\",upload_expires_at as \"uploadExpiresAt\" from rubric where rubric_id=? and exam_id=?",
                rubricId, examId);
    }

    public List<Map<String, Object>> findRubrics(UUID examId) {
        return jdbc.queryForList(
                "select rubric_id as \"rubricId\",status,file_name as \"fileName\",file_size_bytes as \"fileSizeBytes\",content_type as \"contentType\",created_at as \"createdAt\" from rubric where exam_id=? order by created_at desc",
                examId);
    }

    public void deactivateRubrics(UUID examId) {
        jdbc.update("update rubric set status='DRAFT' where exam_id=?", examId);
    }

    public void activateRubric(UUID rubricId, UUID examId) {
        jdbc.update("update rubric set status='ACTIVE' where rubric_id=? and exam_id=?", rubricId, examId);
    }

    public List<Map<String, Object>> findCriteria(UUID examId) {
        return jdbc.queryForList("""
                select c.criterion_id as "criterionId", c.question_id as "questionId", c.label,
                       c.description, c.max_score as "maxScore", c.order_no::int as "orderNo"
                from criterion c join exam_question q on q.question_id=c.question_id
                where q.exam_id=? order by c.question_id, c.order_no
                """, examId);
    }

    public void insertCriterion(UUID criterionId, UUID questionId, String label, String description,
            BigDecimal maxScore, int orderNo) {
        jdbc.update("insert into criterion(criterion_id,question_id,label,description,max_score,order_no) values(?,?,?,?,?,?)",
                criterionId, questionId, label, description, maxScore, orderNo);
    }

    public void supersedeActiveRubrics(UUID examId) {
        jdbc.update("update rubric set status='SUPERSEDED' where exam_id=? and status='ACTIVE' and variant_id is null", examId);
    }

    public String findRubricContent(UUID rubricId, UUID examId) {
        return jdbc.queryForObject("select content::text from rubric where rubric_id=? and exam_id=?", String.class,
                rubricId, examId);
    }

    public boolean updateDraft(UUID examId, String name, String subject, Object examTime, String gradeLevel,
            UUID templateId, BigDecimal scale, boolean crossGradingEnabled, int graderCount,
            BigDecimal differenceThreshold) {
        return jdbc.update("""
                update exam set name=?,subject=?,exam_time=?,grade_level=?,template_id=?,scale=?,
                    cross_grading_enabled=?,grader_count=?,difference_threshold=?,updated_at=now()
                where exam_id=? and status='DRAFT'
                """, name, subject, examTime, gradeLevel, templateId, scale, crossGradingEnabled, graderCount,
                differenceThreshold, examId) == 1;
    }

    public boolean hasActiveRubric(UUID examId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists(select 1 from rubric where exam_id=? and status='ACTIVE')", Boolean.class, examId));
    }

    public BigDecimal totalMaxScore(UUID examId) {
        BigDecimal total = jdbc.queryForObject(
                "select coalesce(sum(max_score),0) from exam_question where exam_id=? and parent_question_id is null",
                BigDecimal.class, examId);
        return total == null ? BigDecimal.ZERO : total;
    }
    public List<BigDecimal> currentVariantTotals(UUID examId) {
        return jdbc.queryForList("select total_score from exam_variant where exam_id=? and superseded_at is null order by variant_code", BigDecimal.class, examId);
    }

    public boolean transitionStatus(UUID examId, String fromStatus, String toStatus) {
        return jdbc.update("update exam set status=?,updated_at=now() where exam_id=? and status=?",
                toStatus, examId, fromStatus) == 1;
    }

    public List<UUID> findExamGraders(UUID examId) {
        return jdbc.queryForList("select user_id from exam_grader where exam_id=? order by added_at", UUID.class, examId);
    }

    public int examGraderCount(UUID examId) {
        Integer count = jdbc.queryForObject("select count(*) from exam_grader where exam_id=?", Integer.class, examId);
        return count == null ? 0 : count;
    }

    public boolean isExamGrader(UUID examId, UUID userId) {
        Integer count = jdbc.queryForObject("select count(*) from exam_grader where exam_id=? and user_id=?",
                Integer.class, examId, userId);
        return count != null && count > 0;
    }

    public void addExamGrader(UUID examId, UUID userId, UUID addedBy) {
        jdbc.update("insert into exam_grader(exam_id,user_id,added_by) values(?,?,?) on conflict do nothing",
                examId, userId, addedBy);
    }

    public int removeExamGrader(UUID examId, UUID userId) {
        return jdbc.update("delete from exam_grader where exam_id=? and user_id=?", examId, userId);
    }
}

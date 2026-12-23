package vn.edu.examgrading.examgrading.service;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.examgrading.examgrading.dto.CreateExamRequest;
import vn.edu.examgrading.examgrading.repository.JdbcExamRepository;
import vn.edu.examgrading.examgrading.storage.RubricFileStorage;
import vn.edu.examgrading.examgrading.storage.RubricStorageProperties;

/** Applies exam business rules before asking the repository to persist data. */
@Service
public class ExamService {
    private final JdbcExamRepository exams;
    private final RubricFileStorage rubricFiles;
    private final RubricStorageProperties rubricStorage;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public ExamService(JdbcExamRepository exams, RubricFileStorage rubricFiles, RubricStorageProperties rubricStorage) {
        this.exams = exams;
        this.rubricFiles = rubricFiles;
        this.rubricStorage = rubricStorage;
    }
    /** Kept for focused legacy unit tests that exercise only exam metadata rules. */
    public ExamService(JdbcExamRepository exams) { this(exams, null, null); }
    public List<Map<String, Object>> list() { return exams.findAll(); }
    public Map<String, Object> detail(UUID examId) { return exams.findById(examId); }

    @Transactional
    public Map<String, Object> create(CreateExamRequest request) {
        String name = required(request.name(), "name");
        String subject = required(request.subject(), "subject");
        boolean crossGrading = request.crossGradingEnabled() != null && request.crossGradingEnabled();
        int graderCount = request.graderCount() == null ? 1 : request.graderCount();
        BigDecimal threshold = request.differenceThreshold() == null ? BigDecimal.ZERO : request.differenceThreshold();
        BigDecimal scale = request.scale() == null ? BigDecimal.TEN : request.scale();
        if (graderCount < 1 || (crossGrading && graderCount < 2) || threshold.signum() < 0 || scale.signum() <= 0) throw new IllegalArgumentException("Invalid grading configuration");

        UUID id = UUID.randomUUID();
        exams.insert(id, "EX-" + id.toString().substring(0, 8).toUpperCase(), name, subject, parseExamTime(request.examTime()), nullable(request.gradeLevel()), request.templateId(), scale, crossGrading, graderCount, threshold);
        return exams.findById(id);
    }

    public List<Map<String, Object>> questions(UUID examId) {
        List<Map<String, Object>> tree = QuestionTree.fromRows(exams.findQuestions(examId));
        QuestionTree.attachCriteria(tree, criteriaByQuestion(exams.findCriteria(examId)));
        return tree;
    }

    private static Map<UUID, List<Map<String, Object>>> criteriaByQuestion(List<Map<String, Object>> rows) {
        Map<UUID, List<Map<String, Object>>> byQuestion = new java.util.LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            byQuestion.computeIfAbsent((UUID) row.get("questionId"), k -> new ArrayList<>()).add(row);
        }
        return byQuestion;
    }
    public List<Map<String, Object>> rubrics(UUID examId) { return exams.findRubrics(examId); }
    public List<Map<String, Object>> variants(UUID examId) { return exams.findVariants(examId); }
    /** Detail used by the office after folder import: the immutable question
     * tree and a short-lived URL for this exact variant's marking guide. */
    public Map<String,Object> variant(UUID examId, UUID variantId) {
        Map<String,Object> variant = exams.findVariant(examId, variantId);
        List<Map<String,Object>> questions = QuestionTree.fromRows(exams.findVariantQuestions(variantId));
        Map<String,Object> result = new java.util.LinkedHashMap<>(variant);
        result.put("questions", questions);
        if (rubricFiles != null) {
            RubricFileStorage.AccessTicket ticket = rubricFiles.presignGet(String.valueOf(variant.get("rubricObjectKey")));
            result.put("rubricPdfAccessUrl", ticket.url()); result.put("rubricFileAccessExpiresAt", ticket.expiresAt());
        }
        return result;
    }

    /** Parses a folder upload without changing storage or the database. */
    public Map<String, Object> previewVariantImport(UUID examId, org.springframework.web.multipart.MultipartFile structure,
            List<org.springframework.web.multipart.MultipartFile> pdfs) throws java.io.IOException {
        VariantImportParser.Parsed parsed = parseVariantFolder(structure, pdfs);
        List<String> errors = new ArrayList<>(parsed.errors());
        Map<String, org.springframework.web.multipart.MultipartFile> files = pdfsByVariant(pdfs, errors);
        for (String code : parsed.variants().keySet()) if (!files.containsKey(code)) errors.add("Thiếu file PDF cho mã đề " + code + " (cần " + code + ".pdf)");
        Set<BigDecimal> scales = new java.util.HashSet<>();
        for (List<VariantImportParser.Item> items : parsed.variants().values()) scales.add(variantTotal(items));
        if (scales.size() > 1) errors.add("Tổng điểm của mọi mã đề phải bằng nhau");
        List<Map<String,Object>> preview = new ArrayList<>();
        for (var entry : parsed.variants().entrySet()) {
            Map<Integer, List<VariantImportParser.Item>> children = new java.util.TreeMap<>();
            Map<Integer, VariantImportParser.Item> parents = new java.util.TreeMap<>();
            for (var item : entry.getValue()) { if (item.child().isBlank()) parents.put(item.question(), item); else children.computeIfAbsent(item.question(), ignored -> new ArrayList<>()).add(item); }
            for (Integer question : children.keySet()) parents.putIfAbsent(question, new VariantImportParser.Item(question, "", BigDecimal.ZERO));
            List<Map<String,Object>> questions = new ArrayList<>(); BigDecimal total=BigDecimal.ZERO;
            for (var parent : parents.entrySet()) { List<VariantImportParser.Item> subs=children.getOrDefault(parent.getKey(), List.of()); BigDecimal score=subs.isEmpty()?parent.getValue().score():subs.stream().map(VariantImportParser.Item::score).reduce(BigDecimal.ZERO,BigDecimal::add); total=total.add(score); List<Map<String,Object>> childRows=new ArrayList<>(); for(var child:subs) childRows.add(Map.of("childQuestion",child.child(),"score",child.score())); questions.add(Map.of("question",parent.getKey(),"score",score,"children",childRows)); }
            preview.add(Map.of("examVariant",entry.getKey(),"totalScore",total,"questions",questions,"pdfPresent",files.containsKey(entry.getKey())));
        }
        return Map.of("valid", errors.isEmpty(), "errors", errors, "variants", preview);
    }

    /** Commits only a fully validated folder. Re-import supersedes each affected
     * code and never changes the variant captured by an existing assignment. */
    @Transactional
    public Map<String,Object> importVariants(UUID examId, org.springframework.web.multipart.MultipartFile structure,
            List<org.springframework.web.multipart.MultipartFile> pdfs) throws java.io.IOException {
        Map<String,Object> preview=previewVariantImport(examId,structure,pdfs);
        @SuppressWarnings("unchecked") List<String> errors=(List<String>)preview.get("errors");
        if (!errors.isEmpty()) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, String.join("; ",errors));
        if (rubricFiles == null) throw new IllegalStateException("Rubric storage is unavailable");
        VariantImportParser.Parsed parsed=parseVariantFolder(structure,pdfs); List<String> ignored=new ArrayList<>();
        Map<String,org.springframework.web.multipart.MultipartFile> files=pdfsByVariant(pdfs,ignored);
        // A multi-variant import becomes the exam's scoring structure. All
        // variants were checked in preview to share this scale.
        exams.updateScale(examId, variantTotal(parsed.variants().values().iterator().next()));
        List<Map<String,Object>> created=new ArrayList<>();
        for (var entry:parsed.variants().entrySet()) {
            String code=entry.getKey(); var pdf=files.get(code); int version=exams.nextVariantVersion(examId,code); UUID variantId=UUID.randomUUID();
            String key="exams/"+examId+"/variants/"+code+"/v"+version+"/rubric.pdf";
            rubricFiles.putPdf(key,pdf.getInputStream(),pdf.getSize());
            BigDecimal total=variantTotal(entry.getValue()); exams.supersedeCurrentVariant(examId,code);
            UUID rubricId=UUID.randomUUID();
            exams.insertVariantRubric(rubricId,examId,version,pdf.getOriginalFilename(),pdf.getSize(),key);
            exams.insertVariant(variantId,examId,code,version,total,rubricId);
            exams.attachRubricToVariant(rubricId,variantId);
            Map<Integer,UUID> parents=new java.util.HashMap<>(); int order=0;
            for (Integer question : questionNumbers(entry.getValue())) { UUID id=UUID.randomUUID(); parents.put(question,id); BigDecimal score=hasChildren(entry.getValue(),question)?childTotal(entry.getValue(),question):parentScore(entry.getValue(),question); exams.insertVariantQuestion(id,variantId,null,question,null,"C"+question,score,++order); }
            for (var item:entry.getValue()) if (!item.child().isBlank()) exams.insertVariantQuestion(UUID.randomUUID(),variantId,parents.get(item.question()),item.question(),item.child(),"C"+item.question()+item.child(),item.score(),++order);
            created.add(Map.of("variantId",variantId,"examVariant",code,"version",version,"totalScore",total));
        }
        return Map.of("imported",created);
    }
    private static VariantImportParser.Parsed parseVariantFolder(org.springframework.web.multipart.MultipartFile structure,List<org.springframework.web.multipart.MultipartFile> pdfs) throws java.io.IOException {
        if(structure==null||structure.isEmpty()||structure.getOriginalFilename()==null||!structure.getOriginalFilename().equalsIgnoreCase("structure.xlsx")) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY,"Thiếu structure.xlsx");
        return VariantImportParser.parse(structure.getInputStream());
    }
    private static Map<String,org.springframework.web.multipart.MultipartFile> pdfsByVariant(List<org.springframework.web.multipart.MultipartFile> pdfs,List<String> errors) throws java.io.IOException { Map<String,org.springframework.web.multipart.MultipartFile> result=new java.util.LinkedHashMap<>(); for(var pdf:pdfs==null?List.<org.springframework.web.multipart.MultipartFile>of():pdfs){String name=pdf.getOriginalFilename()==null?"":pdf.getOriginalFilename(); if(!name.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")){errors.add("File "+name+" không phải PDF");continue;} String code=name.substring(0,name.length()-4); if(code.isBlank()||result.putIfAbsent(code,pdf)!=null) errors.add("Trùng file PDF cho mã đề "+code); try(var in=pdf.getInputStream()){byte[] header=in.readNBytes(5);if(header.length<5||header[0]!='%'||header[1]!='P'||header[2]!='D'||header[3]!='F'||header[4]!='-')errors.add("File "+name+" không phải PDF hợp lệ");}} return result; }
    private static boolean hasChildren(List<VariantImportParser.Item> items,int question){return items.stream().anyMatch(i->i.question()==question&&!i.child().isBlank());}
    private static BigDecimal childTotal(List<VariantImportParser.Item> items,int question){return items.stream().filter(i->i.question()==question&&!i.child().isBlank()).map(VariantImportParser.Item::score).reduce(BigDecimal.ZERO,BigDecimal::add);}
    private static BigDecimal parentScore(List<VariantImportParser.Item> items, int question) { return items.stream().filter(i -> i.question() == question && i.child().isBlank()).map(VariantImportParser.Item::score).findFirst().orElse(BigDecimal.ZERO); }
    private static java.util.SortedSet<Integer> questionNumbers(List<VariantImportParser.Item> items) { java.util.SortedSet<Integer> numbers = new java.util.TreeSet<>(); for (var item : items) numbers.add(item.question()); return numbers; }
    private static BigDecimal variantTotal(List<VariantImportParser.Item> items){return questionNumbers(items).stream().map(question -> hasChildren(items,question)?childTotal(items,question):parentScore(items,question)).reduce(BigDecimal.ZERO,BigDecimal::add);}

    /** Supplies a short-lived signed URL rather than exposing a MinIO object key. */
    public Map<String, Object> rubricPdf(UUID examId, UUID rubricId) {
        Map<String, Object> rubric = exams.findRubric(rubricId, examId);
        String objectKey = nullable(rubric.get("objectKey"));
        if (objectKey == null || "UPLOADING".equals(rubric.get("status"))) {
            throw new IllegalArgumentException("Rubric PDF chưa sẵn sàng để xem");
        }
        RubricFileStorage.AccessTicket ticket = rubricFiles.presignGet(objectKey);
        return Map.of("rubricId", rubricId, "fileName", rubric.get("fileName"),
                "url", ticket.url(), "expiresAt", ticket.expiresAt());
    }

    @Transactional
    public Map<String, Object> setTemplate(UUID examId, UUID templateId) {
        if (templateId == null) throw new IllegalArgumentException("templateId is required");
        if (!exams.setTemplate(examId, templateId)) throw new IllegalArgumentException("exam not found");
        return exams.findById(examId);
    }

    @Transactional
    public Map<String, Object> addQuestion(UUID examId, Map<String, Object> body) {
        BigDecimal maxScore = decimal(body, "maxScore", null);
        int orderNo = integer(body, "orderNo", 0);
        if (maxScore == null || maxScore.signum() < 0) throw new IllegalArgumentException("invalid maxScore");
        if (orderNo < 1) throw new IllegalArgumentException("orderNo is required");
        UUID parentQuestionId = uuid(body.get("parentQuestionId"));
        if (parentQuestionId != null && !exams.questionBelongsToExam(parentQuestionId, examId)) throw new IllegalArgumentException("parentQuestionId does not belong to this exam");
        UUID id = UUID.randomUUID();
        String itemCode = nullable(body.get("itemCode"));
        if (itemCode == null) itemCode = parentQuestionId == null ? "C" + orderNo : "C" + orderNo + "a";
        exams.insertQuestion(id, examId, parentQuestionId, itemCode, orderNo, required(nullable(body.get("content")), "content"), maxScore, bool(body, "required", true));
        insertCriteria(examId, id, body.get("criteria"), maxScore);
        return Map.of("questionId", id, "examId", examId, "parentQuestionId", parentQuestionId == null ? "" : parentQuestionId, "itemCode", itemCode, "orderNo", orderNo, "maxScore", maxScore);
    }

    /** Replaces an exam's rubric tree. Only leaves carry an editable maximum score; the exam scale follows their total. */
    @Transactional
    public List<Map<String, Object>> replaceQuestionTree(UUID examId, Map<String, Object> body) {
        Object rawItems = body == null ? null : body.get("items");
        if (!(rawItems instanceof List<?> items) || items.isEmpty()) throw new IllegalArgumentException("items is required");
        if (exams.assignmentCount(examId) > 0) throw new IllegalStateException("QUESTION_TREE_LOCKED_AFTER_ASSIGNMENT");
        exams.deleteQuestions(examId);
        int[] order = {0};
        BigDecimal scale = BigDecimal.ZERO;
        for (Object item : items) scale = scale.add(insertTreeItem(examId, null, map(item), order));
        exams.updateScale(examId, scale);
        return questions(examId);
    }

    private BigDecimal insertTreeItem(UUID examId, UUID parentId, Map<String, Object> item, int[] order) {
        String code = required(nullable(item.get("code")), "item code");
        String content = required(nullable(item.get("content")), "item content");
        List<?> children = item.get("children") instanceof List<?> list ? list : List.of();
        UUID id = UUID.randomUUID();
        int currentOrder = ++order[0];
        if (children.isEmpty()) {
            BigDecimal score = decimal(item, "maxScore", null);
            if (score == null || score.signum() < 0) throw new IllegalArgumentException("Leaf " + code + " must have a non-negative maxScore");
            exams.insertQuestion(id, examId, parentId, code, currentOrder, content, score, bool(item, "required", true));
            insertCriteria(examId, id, item.get("criteria"), score);
            return score;
        }
        exams.insertQuestion(id, examId, parentId, code, currentOrder, content, BigDecimal.ZERO, bool(item, "required", true));
        BigDecimal total = BigDecimal.ZERO;
        for (Object child : children) total = total.add(insertTreeItem(examId, id, map(child), order));
        exams.updateQuestionMaxScore(id, total);
        return total;
    }

    /**
     * FR-004: imports the first DOCX table as a {@code DOCX_TABLE} rubric in
     * DRAFT — never auto-activates. 415 for non-DOCX, 422
     * {@code UNSUPPORTED_DOCX_TABLE} for nested tables/abnormal merges.
     */
    @Transactional
    public Map<String, Object> importDocxRubric(UUID examId, org.springframework.web.multipart.MultipartFile file)
            throws java.io.IOException {
        if (file == null || file.isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, "EMPTY_FILE");
        }
        String filename = file.getOriginalFilename() == null ? ""
            : file.getOriginalFilename().toLowerCase(java.util.Locale.ROOT);
        String contentType = file.getContentType() == null ? ""
            : file.getContentType().toLowerCase(java.util.Locale.ROOT);
        boolean docxHint = filename.endsWith(".docx")
            || contentType.contains("wordprocessingml") || contentType.contains("officedocument");
        if (!docxHint) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE");
        }
        DocxRubricParser.Parsed parsed;
        try {
            parsed = DocxRubricParser.parse(file.getInputStream());
        } catch (DocxRubricParser.NotDocxException e) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE");
        } catch (DocxRubricParser.UnsupportedTableException e) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, "UNSUPPORTED_DOCX_TABLE");
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (DocxRubricParser.Row row : parsed.rows()) {
            List<Map<String, Object>> cells = new ArrayList<>();
            for (DocxRubricParser.Cell cell : row.cells()) {
                cells.add(Map.of("text", cell.text(), "rowspan", cell.rowspan(), "colspan", cell.colspan()));
            }
            rows.add(Map.of("cells", cells));
        }
        UUID id = UUID.randomUUID();
        try {
            exams.insertRubric(id, examId, objectMapper.writeValueAsString(
                Map.of("type", "DOCX_TABLE", "rows", rows)));
        } catch (Exception e) {
            throw new IllegalStateException("cannot serialize rubric content", e);
        }
        List<Map<String, Object>> suggestions = new ArrayList<>();
        for (DocxRubricParser.Suggestion s : parsed.suggestions()) {
            suggestions.add(Map.of("questionOrder", s.questionOrder(), "maxScore", s.maxScore(),
                "sourceText", s.sourceText()));
        }
        return Map.of("rubricId", id, "status", "DRAFT",
            "table", Map.of("rows", rows), "scoreSuggestions", suggestions);
    }

    @Transactional
    public Map<String, Object> createRubric(UUID examId, Map<String, Object> body) {
        UUID id = UUID.randomUUID();
        exams.insertRubric(id, examId, String.valueOf(body.getOrDefault("content", "{}")));
        return Map.of("rubricId", id, "status", "DRAFT");
    }

    /** Starts a browser-to-MinIO PDF upload through the Gateway; no rubric bytes hit this service. */
    @Transactional
    public Map<String, Object> initiateRubricUpload(UUID examId, Map<String, Object> body) {
        String fileName = required(nullable(body.get("fileName")), "fileName");
        String contentType = nullable(body.get("contentType"));
        long fileSize = longValue(body.get("fileSizeBytes"), "fileSizeBytes");
        if (!"application/pdf".equalsIgnoreCase(contentType)) throw new IllegalArgumentException("Rubric phải là file PDF");
        if (fileSize < 1 || fileSize > rubricStorage.maxPdfBytes()) throw new IllegalArgumentException("Kích thước rubric PDF không hợp lệ");

        UUID rubricId = UUID.randomUUID();
        String objectKey = "exams/" + examId + "/rubrics/" + rubricId + ".pdf";
        RubricFileStorage.UploadTicket ticket = rubricFiles.presignPost(objectKey, fileSize);
        exams.insertRubricUpload(rubricId, examId, fileName, fileSize, "application/pdf", objectKey,
                OffsetDateTime.ofInstant(ticket.expiresAt(), java.time.ZoneOffset.UTC));
        return Map.of("rubricId", rubricId, "status", "UPLOADING", "upload", Map.of("url", ticket.url(), "fields", ticket.fields()), "uploadExpiresAt", ticket.expiresAt());
    }

    @Transactional
    public Map<String, Object> completeRubricUpload(UUID examId, UUID rubricId) {
        Map<String, Object> rubric = exams.findRubric(rubricId, examId);
        if (!"UPLOADING".equals(rubric.get("status"))) return rubric;
        Object expiry = rubric.get("uploadExpiresAt");
        if (expiry instanceof OffsetDateTime time && time.isBefore(OffsetDateTime.now())) throw new IllegalStateException("RUBRIC_UPLOAD_EXPIRED");
        long declaredSize = ((Number) rubric.get("fileSizeBytes")).longValue();
        String objectKey = (String) rubric.get("objectKey");
        long actualSize = rubricFiles.size(objectKey).orElseThrow(() -> new IllegalStateException("RUBRIC_UPLOAD_NOT_FOUND"));
        if (actualSize != declaredSize) throw new IllegalStateException("RUBRIC_FILE_SIZE_MISMATCH");
        exams.completeRubricUpload(rubricId, examId);
        return exams.findRubric(rubricId, examId);
    }

    @Transactional
    public Map<String, Object> activateRubric(UUID examId, UUID rubricId, Map<String, Object> body) {
        if (!bool(body, "confirmed", false)) throw new IllegalArgumentException("CONFIRMATION_REQUIRED");
        validateRubricScale(examId, rubricId);
        exams.supersedeActiveRubrics(examId);
        exams.activateRubric(rubricId, examId);
        return Map.of("rubricId", rubricId, "status", "ACTIVE");
    }

    /**
     * BR-001: a MANUAL rubric's per-question criteria must sum to that
     * question's maxScore ({@code questionOrder} maps to leaf {@code order_no}).
     * DOCX_TABLE rubrics carry no structured scores and are skipped.
     */
    private void validateRubricScale(UUID examId, UUID rubricId) {
        String content = exams.findRubricContent(rubricId, examId);
        if (content == null) return;
        try {
            Map<String, Object> parsed = objectMapper.readValue(content, new TypeReference<>() { });
            if (!"MANUAL".equals(parsed.get("type")) || !(parsed.get("items") instanceof List<?> items)) return;
            Map<Integer, BigDecimal> maxByOrder = new java.util.HashMap<>();
            Set<UUID> parents = new HashSet<>();
            List<Map<String, Object>> rows = exams.findQuestions(examId);
            for (Map<String, Object> row : rows) {
                if (row.get("parentQuestionId") != null) parents.add((UUID) row.get("parentQuestionId"));
            }
            for (Map<String, Object> row : rows) {
                if (!parents.contains(row.get("questionId"))) {
                    maxByOrder.put((Integer) row.get("orderNo"), (BigDecimal) row.get("maxScore"));
                }
            }
            for (Object raw : items) {
                if (!(raw instanceof Map<?, ?> item) || !(item.get("criteria") instanceof List<?> criteria)
                    || criteria.isEmpty() || !(item.get("questionOrder") instanceof Number order)) continue;
                BigDecimal questionMax = maxByOrder.get(order.intValue());
                if (questionMax == null) continue;
                BigDecimal sum = BigDecimal.ZERO;
                for (Object c : criteria) {
                    if (c instanceof Map<?, ?> criterion && criterion.get("maxScore") instanceof Number n) {
                        sum = sum.add(new BigDecimal(n.toString()));
                    }
                }
                if (sum.signum() > 0 && sum.compareTo(questionMax) != 0) {
                    throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, "SCORE_SCALE_MISMATCH");
                }
            }
        } catch (org.springframework.web.server.ResponseStatusException e) {
            throw e;
        } catch (Exception ignored) {
            // Unparseable/foreign rubric content: nothing structured to validate.
        }
    }

    /** PATCH /exams/{id}: merges provided fields over the current draft; §3.2 forbids edits once ACTIVE. */
    @Transactional
    public Map<String, Object> update(UUID examId, Map<String, Object> body) {
        Map<String, Object> exam = exams.findById(examId);
        if (!"DRAFT".equals(exam.get("status"))) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "EXAM_NOT_DRAFT");
        }
        String name = body.containsKey("name") ? required(nullable(body.get("name")), "name") : (String) exam.get("name");
        String subject = body.containsKey("subject") ? required(nullable(body.get("subject")), "subject") : (String) exam.get("subject");
        Object examTime = body.containsKey("examTime") ? parseExamTime(nullable(body.get("examTime"))) : exam.get("examTime");
        String gradeLevel = body.containsKey("gradeLevel") ? nullable(body.get("gradeLevel")) : (String) exam.get("gradeLevel");
        UUID templateId = body.containsKey("templateId") ? uuid(body.get("templateId")) : uuid(exam.get("templateId"));
        BigDecimal scale = body.containsKey("scale") ? decimal(body, "scale", null) : (BigDecimal) exam.get("scale");
        boolean crossGrading = body.containsKey("crossGradingEnabled") ? bool(body, "crossGradingEnabled", false) : Boolean.TRUE.equals(exam.get("crossGradingEnabled"));
        int graderCount = body.containsKey("graderCount") ? integer(body, "graderCount", 0) : ((Number) exam.get("graderCount")).intValue();
        BigDecimal threshold = body.containsKey("differenceThreshold") ? decimal(body, "differenceThreshold", null) : (BigDecimal) exam.get("differenceThreshold");
        if (graderCount < 1 || (crossGrading && graderCount < 2) || threshold == null || threshold.signum() < 0 || scale == null || scale.signum() <= 0) {
            throw new IllegalArgumentException("Invalid grading configuration");
        }
        if (templateId == null) throw new IllegalArgumentException("templateId is required");
        if (!exams.updateDraft(examId, name, subject, examTime, gradeLevel, templateId, scale, crossGrading, graderCount, threshold)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "EXAM_NOT_DRAFT");
        }
        return exams.findById(examId);
    }

    /** §3.2 DRAFT → ACTIVE: needs a template, an ACTIVE rubric, and leaf scores summing to scale. */
    @Transactional
    public Map<String, Object> activate(UUID examId) {
        Map<String, Object> exam = exams.findById(examId);
        if (!"DRAFT".equals(exam.get("status"))) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "EXAM_NOT_DRAFT");
        }
        if (exam.get("templateId") == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, "EXAM_TEMPLATE_REQUIRED");
        }
        if (!exams.hasActiveRubric(examId)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, "EXAM_NO_ACTIVE_RUBRIC");
        }
        List<BigDecimal> variantTotals = exams.currentVariantTotals(examId);
        if (variantTotals == null) variantTotals = List.of(); // legacy focused mocks
        BigDecimal total = variantTotals.isEmpty() ? exams.totalMaxScore(examId) : variantTotals.getFirst();
        BigDecimal scale = (BigDecimal) exam.get("scale");
        if (total.compareTo(scale) != 0 || variantTotals.stream().anyMatch(value -> value.compareTo(scale) != 0)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, "SCORE_SCALE_MISMATCH");
        }
        exams.transitionStatus(examId, "DRAFT", "ACTIVE");
        return exams.findById(examId);
    }

    /** §3.2 ACTIVE → CLOSED; terminal state, no way back. */
    @Transactional
    public Map<String, Object> close(UUID examId) {
        Map<String, Object> exam = exams.findById(examId);
        if (!"ACTIVE".equals(exam.get("status"))) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "EXAM_NOT_ACTIVE");
        }
        exams.transitionStatus(examId, "ACTIVE", "CLOSED");
        return exams.findById(examId);
    }

    /**
     * FR-002/BR-001: optional per-question criteria. When present, their
     * maxScore values must sum exactly to the question maxScore, otherwise
     * 422 {@code CRITERIA_SUM_MISMATCH}.
     */
    private void insertCriteria(UUID examId, UUID questionId, Object rawCriteria, BigDecimal questionMax) {
        if (!(rawCriteria instanceof List<?> criteria) || criteria.isEmpty()) return;
        BigDecimal sum = BigDecimal.ZERO;
        List<Map<String, Object>> parsed = new ArrayList<>();
        for (Object raw : criteria) {
            Map<String, Object> criterion = map(raw);
            String label = required(nullable(criterion.get("label")), "criterion label");
            BigDecimal maxScore = decimal(criterion, "maxScore", null);
            if (maxScore == null || maxScore.signum() <= 0) throw new IllegalArgumentException("criterion maxScore must be positive");
            sum = sum.add(maxScore);
            Map<String, Object> parsedCriterion = new java.util.HashMap<>();
            parsedCriterion.put("label", label);
            parsedCriterion.put("description", nullable(criterion.get("description")));
            parsedCriterion.put("maxScore", maxScore);
            parsed.add(parsedCriterion);
        }
        if (sum.compareTo(questionMax) != 0) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, "CRITERIA_SUM_MISMATCH");
        }
        int order = 0;
        for (Map<String, Object> criterion : parsed) {
            exams.insertCriterion(UUID.randomUUID(), questionId, (String) criterion.get("label"),
                (String) criterion.get("description"), (BigDecimal) criterion.get("maxScore"), ++order);
        }
    }

    private static OffsetDateTime parseExamTime(String value) {
        String normalized = nullable(value);
        if (normalized == null) return null;
        try { return OffsetDateTime.parse(normalized.endsWith("Z") || normalized.matches(".*[+-]\\d{2}:\\d{2}$") ? normalized : normalized + "+07:00"); }
        catch (DateTimeParseException exception) { throw new IllegalArgumentException("examTime must be an ISO-8601 date-time"); }
    }
    private static String required(String value, String key) { if (value == null) throw new IllegalArgumentException(key + " is required"); return value; }
    private static String nullable(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String nullable(Object value) { return value == null ? null : nullable(value.toString()); }
    private static int integer(Map<String, Object> body, String key, int fallback) { Object value = body.get(key); return value == null ? fallback : Integer.parseInt(value.toString()); }
    private static long longValue(Object value, String key) { if (value == null) throw new IllegalArgumentException(key + " is required"); try { return Long.parseLong(value.toString()); } catch (NumberFormatException exception) { throw new IllegalArgumentException(key + " must be a number"); } }
    private static boolean bool(Map<String, Object> body, String key, boolean fallback) { Object value = body.get(key); return value == null ? fallback : Boolean.parseBoolean(value.toString()); }
    private static BigDecimal decimal(Map<String, Object> body, String key, BigDecimal fallback) { Object value = body.get(key); return value == null || value.toString().isBlank() ? fallback : new BigDecimal(value.toString()); }
    private static UUID uuid(Object value) { try { return value == null || value.toString().isBlank() ? null : UUID.fromString(value.toString()); } catch (IllegalArgumentException exception) { throw new IllegalArgumentException("parentQuestionId is invalid"); } }
    @SuppressWarnings("unchecked") private static Map<String, Object> map(Object value) { if (!(value instanceof Map<?, ?> raw)) throw new IllegalArgumentException("Each rubric item must be an object"); return (Map<String, Object>) raw; }
}

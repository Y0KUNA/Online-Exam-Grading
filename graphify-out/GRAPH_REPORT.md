# Graph Report - Online-Exam-Grading  (2026-12-07)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 3196 nodes · 10251 edges · 161 communities (87 shown, 74 thin omitted)
- Extraction: 87% EXTRACTED · 13% INFERRED · 0% AMBIGUOUS · INFERRED: 1349 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `a51b98de`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.springframework.http.ResponseEntity
- org.springframework.jdbc.core.JdbcTemplate
- SubmissionRepositoryMarker
- uuid
- SchedulerJobsIT
- DocxRubricParserTest.java
- InternalSubmissionControllerTest
- InternalReviewController
- .processValidateJob
- SubmissionUploadServiceImplTest
- .completeReplacement
- AppView.jsx
- ExportService
- Override
- org.springframework.stereotype.Component
- RetentionSchedulerIT
- CandidateController
- SubmissionPublicApiIT
- org.junit.jupiter.api.Test
- org.junit.jupiter.api.BeforeEach
- .filter
- Submission
- JdbcExamRepository
- ReviewController
- SubmissionBindingRepositoryTest
- ReviewControllerTest
- SecurityConfig.java
- interval
- environment
- package.json
- httpstatus
- PageMasker.java
- .verify
- api-gateway/src/main/resources/application.yml
- examgrading/config/OutboxConfig.java
- JdbcSubmissionRepository
- SubmissionController.java
- org.springframework.context.annotation.Bean
- AssignmentService
- org.springframework.web.bind.annotation.PostMapping
- rubric-storage
- AnonymizationPreviewService
- AuthController.java
- InternalGradingControllerIT
- app.auth
- StorageAccessFilterTest.java
- IdentityClient
- app
- OutboxRelayIT
- SubmissionUploadServiceImplTest.java
- OutboxEventRecord
- .sign
- PageMasker
- MaskRegions
- UserAccount
- index.js
- .init
- OutboxDeliveryException
- .sign
- InternalGradingControllerTest
- ExamServiceTest
- UserLookupControllerTest
- org.springframework.boot.autoconfigure.SpringBootApplication
- JdbcOutboxRelay
- .verify
- .finalize
- storage
- JdbcOutboxRelayTest
- org.springframework.context.annotation.Configuration
- RubricFileStorage
- .saveScores
- UserRole
- config/RequestLoggingFilter.java
- OutboxMessage
- ReplayGuard
- build_rubric_docx.py
- .register
- SchedulerJobsIT.java
- PaperTemplateController
- .replaceQuestionTree
- ReviewFlowIT
- ProcessingJobReconcilerTest
- .verify
- args
- services
- HttpReviewClient
- IdentityAuthService
- IdempotencyRecord
- useExamWorkspace.js
- UploadCleanupJobTest
- PageMaskerTest
- UserAccountRepository
- org.springframework.transaction.annotation.Transactional
- SubmissionEventsController
- JdbcProcessingJobRepository
- GatewaySecurityConfig.java
- CorrelationIdFilter.java
- .singleReviewAssign_rejectsUnauthorizedReview
- spring
- environment
- minio
- HttpSubmissionClient
- .activateRubric
- InternalPathNotFoundFilter
- CursorCodec
- .replay
- SubmissionOutboxRelay.java
- volumes
- rabbitmq
- datasource
- api.js
- datasource
- JdbcFinalResultRepository
- datasource
- storage
- POSTGRES_DB
- HttpIdentityExportClient
- jobs
- spring
- submission-service
- services
- BulkAssignmentRequest
- .oxlintrc.json
- InternalOutboxController
- submission-service/src/main/resources/application.yml
- app
- pdf
- preview
- healthcheck
- ExamStatus
- SchedulingConfig.java
- ReviewStatus
- datasource
- Headers
- depends_on
- include
- JwtConfig
- ExamRepositoryMarker.java
- GradingServiceMarker.java
- UserRepositoryMarker.java
- IdentityServiceMarker.java
- ReviewRepositoryMarker.java
- ResultReviewServiceMarker.java
- ProcessingJobConsumer.java

## God Nodes (most connected - your core abstractions)
1. `Override` - 160 edges
2. `SubmissionUploadServiceImplTest` - 85 edges
3. `ReviewControllerTest` - 69 edges
4. `Submission` - 60 edges
5. `PurgeClient` - 56 edges
6. `SubmissionRepositoryMarker` - 54 edges
7. `SubmissionStatus` - 52 edges
8. `SubmissionUploadServiceImpl` - 52 edges
9. `ObjectStorageGateway` - 49 edges
10. `ExamFileRepository` - 47 edges

## Surprising Connections (you probably didn't know these)
- `AssignmentService` --references--> `JdbcOutboxPublisher`  [EXTRACTED]
  exam-grading-service/src/main/java/vn/edu/examgrading/examgrading/service/AssignmentService.java → common/src/main/java/vn/edu/examgrading/common/outbox/JdbcOutboxPublisher.java
- `InternalReviewController` --references--> `JdbcOutboxPublisher`  [EXTRACTED]
  result-review-service/src/main/java/vn/edu/examgrading/resultreview/controller/InternalReviewController.java → common/src/main/java/vn/edu/examgrading/common/outbox/JdbcOutboxPublisher.java
- `ReviewController` --references--> `JdbcOutboxPublisher`  [EXTRACTED]
  result-review-service/src/main/java/vn/edu/examgrading/resultreview/controller/ReviewController.java → common/src/main/java/vn/edu/examgrading/common/outbox/JdbcOutboxPublisher.java
- `ReviewControllerTest` --references--> `JdbcOutboxPublisher`  [EXTRACTED]
  result-review-service/src/test/java/vn/edu/examgrading/resultreview/controller/ReviewControllerTest.java → common/src/main/java/vn/edu/examgrading/common/outbox/JdbcOutboxPublisher.java
- `OutboxRelayIT` --references--> `JdbcOutboxPublisher`  [EXTRACTED]
  result-review-service/src/test/java/vn/edu/examgrading/resultreview/outbox/OutboxRelayIT.java → common/src/main/java/vn/edu/examgrading/common/outbox/JdbcOutboxPublisher.java

## Import Cycles
- None detected.

## Communities (161 total, 74 thin omitted)

### Community 0 - "org.springframework.http.ResponseEntity"
Cohesion: 0.06
Nodes (16): ApiError, GlobalExceptionHandler, IdentityExceptionHandler, PseudonymController, PseudonymLookupItem, PseudonymLookupRequest, PseudonymLookupResponse, PseudonymRequest (+8 more)

### Community 1 - "org.springframework.jdbc.core.JdbcTemplate"
Cohesion: 0.06
Nodes (10): ApiError, JdbcOutboxPublisher, ResultClient, SubmissionClient, ExamGradingClient, PurgeClient, CouncilDecisionRequest, ReviewAgingMetrics (+2 more)

### Community 2 - "SubmissionRepositoryMarker"
Cohesion: 0.08
Nodes (31): IdentityClient, ResultClient, ReviewRequest, SubmissionStatus, ANONYMIZING, COMPLETED, FAILED, FINALIZED (+23 more)

### Community 3 - "uuid"
Cohesion: 0.05
Nodes (4): CursorPage, ServiceRequestSigner, ReviewAssignmentRequest, JdbcAssignmentRepository

### Community 4 - "SchedulerJobsIT"
Cohesion: 0.06
Nodes (12): StorageConfig, JdbcSubmissionEventRepository, Entry, InMemoryObjectStorage, ObjectKeyFactory, ObjectInfo, StoredObject, UploadTicket (+4 more)

### Community 5 - "DocxRubricParserTest.java"
Cohesion: 0.05
Nodes (19): AuditEntry, AuditLogger, RedactingAuditLogger, SensitiveDataRedactor, Cell, DocxRubricParser, NotDocxException, OpenMerge (+11 more)

### Community 6 - "InternalSubmissionControllerTest"
Cohesion: 0.09
Nodes (6): InternalSubmissionController, SubmissionStatusMachine, AccessTicket, InternalSubmissionControllerIT, InternalSubmissionControllerTest, SubmissionStatusMachineTest

### Community 7 - "InternalReviewController"
Cohesion: 0.07
Nodes (6): ParameterizedTypeReference<Map<String, Object>>, InternalReviewController, com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>, InternalReviewControllerIT, InternalReviewControllerTest, ReconcileGradingJobTest

### Community 8 - ".processValidateJob"
Cohesion: 0.09
Nodes (5): ValidateJobMessage, ValidationException, TemplateInfo, JobInfo, ValidationWorkerTest

### Community 9 - "SubmissionUploadServiceImplTest"
Cohesion: 0.11
Nodes (4): UpdatePseudonymRequest, ExamFileVersion, OriginalFile, SubmissionUploadServiceImplTest

### Community 10 - ".completeReplacement"
Cohesion: 0.09
Nodes (4): GradingClient, ReplaceFileRequest, FileReplacementRepository, Replacement

### Community 11 - "AppView.jsx"
Cohesion: 0.11
Nodes (37): accessTypes, AppView(), AssignmentModal(), CouncilDecision(), CouncilExam(), CouncilExamResources(), CouncilHome(), CreateModal() (+29 more)

### Community 12 - "ExportService"
Cohesion: 0.09
Nodes (6): ParameterizedTypeReference<Map<String, Object>>, ExportService, ExportTable, GraderBlock, ExportControllerIT, ExportServiceTest

### Community 13 - "Override"
Cohesion: 0.07
Nodes (7): SubmissionClient, ResultClient, ResultClient, SubmissionClient, JdbcExamFileRepository, JdbcFileReplacementRepository, Override

### Community 14 - "org.springframework.stereotype.Component"
Cohesion: 0.13
Nodes (3): HmacSigner, SubmissionBindingReleaseRequest, SubmissionBindingRequest

### Community 15 - "RetentionSchedulerIT"
Cohesion: 0.10
Nodes (6): RetentionScheduler, FinalResultRepository, PurgeCandidate, PurgeClientTest, RetentionSchedulerIT, RetentionSchedulerTest

### Community 16 - "CandidateController"
Cohesion: 0.09
Nodes (4): CandidateController, CsvRecord, CandidateControllerIT, CandidateControllerTest

### Community 17 - "SubmissionPublicApiIT"
Cohesion: 0.08
Nodes (3): SubmissionController, SubmissionServiceMarker, SubmissionPublicApiIT

### Community 18 - "org.junit.jupiter.api.Test"
Cohesion: 0.10
Nodes (3): GatewaySecurityConfigTest, HmacSignerTest, SubmissionControllerTest

### Community 20 - ".filter"
Cohesion: 0.14
Nodes (7): Counter, LoginRateLimitFilter, MinioPathNotFoundFilter, RequestLoggingFilter, StorageAccessFilter, StorageRateLimitFilter, Window

### Community 21 - "Submission"
Cohesion: 0.09
Nodes (3): Submission, CursorPosition, SubmissionUploadServiceImpl

### Community 23 - "ReviewController"
Cohesion: 0.09
Nodes (4): ParameterizedTypeReference<Map<String, Object>>, ReviewController, ScoreDecision, ReviewControllerIT

### Community 24 - "SubmissionBindingRepositoryTest"
Cohesion: 0.09
Nodes (7): SubmissionBindingController, SubmissionBindingReleaseRequest, SubmissionBindingRequest, SubmissionBindingResponse, BindingInfo, SubmissionBindingControllerTest, SubmissionBindingRepositoryTest

### Community 27 - "interval"
Cohesion: 0.09
Nodes (33): healthcheck, ports, postgres-result-review, interval, retries, test, timeout, healthcheck (+25 more)

### Community 28 - "environment"
Cohesion: 0.09
Nodes (33): AUTH_LOCAL_ENABLED, BOOTSTRAP_ADMIN_PASSWORD, BOOTSTRAP_ADMIN_USERNAME, BOOTSTRAP_COUNCIL_NAME, BOOTSTRAP_COUNCIL_PASSWORD, BOOTSTRAP_COUNCIL_USERNAME, BOOTSTRAP_OFFICE_NAME, DB_PASSWORD (+25 more)

### Community 29 - "package.json"
Cohesion: 0.08
Nodes (28): dependencies, pdfjs-dist@^6.5.438, react@^19.2.8, react-dom@^19.2.8, devDependencies, oxlint@^1.81.0, @types/react@^19.2.18, @types/react-dom@^19.2.7 (+20 more)

### Community 33 - "api-gateway/src/main/resources/application.yml"
Cohesion: 0.07
Nodes (27): app.login.rate-limit-per-minute, app.storage, max-pdf-bytes, rate-limit-per-minute, upstream-host, gateway, httpclient, routes (+19 more)

### Community 34 - "examgrading/config/OutboxConfig.java"
Cohesion: 0.12
Nodes (6): OutboxRoute, OutboxRoute, OutboxRoute, OutboxConfig, OutboxConfig, ReconcileGradingJob

### Community 36 - "SubmissionController.java"
Cohesion: 0.16
Nodes (3): ExamGraderController, SubmissionBindingQueryController, ExportController

### Community 38 - "AssignmentService"
Cohesion: 0.13
Nodes (3): AssignmentController, AssignmentService, TransactionSynchronization

### Community 40 - "rubric-storage"
Cohesion: 0.08
Nodes (24): app, app.internal.hmac-secret, rubric-storage, password, url, username, management.endpoints.web.exposure.include, access-key (+16 more)

### Community 41 - "AnonymizationPreviewService"
Cohesion: 0.19
Nodes (6): AnonymizationPreviewController, AnonymizationPreviewService, PreviewRequest, PreviewResult, RegionBody, AnonymizationPreviewServiceTest

### Community 42 - "AuthController.java"
Cohesion: 0.11
Nodes (4): AuthController, ChangePasswordRequest, LoginRequest, LoginResponse

### Community 44 - "app.auth"
Cohesion: 0.08
Nodes (23): app.auth, bootstrap-council-name, bootstrap-council-password, bootstrap-council-username, bootstrap-office-name, bootstrap-password, bootstrap-username, issuer (+15 more)

### Community 46 - "IdentityClient"
Cohesion: 0.15
Nodes (4): IdentityClient, UserInfo, GraderRegistryService, GraderRegistryServiceTest

### Community 47 - "app"
Cohesion: 0.09
Nodes (22): app, internal, remark, retention, services, password, url, username (+14 more)

### Community 49 - "SubmissionUploadServiceImplTest.java"
Cohesion: 0.14
Nodes (4): SubmissionError, CompleteSubmissionResponse, InitSubmissionRequest, SubmissionPageResponse

### Community 50 - "OutboxEventRecord"
Cohesion: 0.15
Nodes (4): HttpPostOutboxRoute, OutboxEventRecord, SubmissionFinalizeOutboxRoute, SubmissionStatusOutboxRoute

### Community 51 - ".sign"
Cohesion: 0.16
Nodes (8): SignedServiceRequest, HttpExamGradingClient, ParameterizedTypeReference<Map<String, Object>>, ParameterizedTypeReference<Map<String, Object>>, ParameterizedTypeReference<Map<String, Object>>, ParameterizedTypeReference<Map<String, Object>>, ParameterizedTypeReference<Map<String, Object>>, ParameterizedTypeReference<Map<String, Object>>

### Community 52 - "PageMasker"
Cohesion: 0.20
Nodes (4): LimitExceededException, MaskException, PageMasker, RenderedSide

### Community 53 - "MaskRegions"
Cohesion: 0.23
Nodes (7): CropRegion, CutRegion, MaskRegions, RedactionRegion, Region, MauGiacThiProbeTest, V1AnonymizeScratchTest

### Community 55 - "index.js"
Cohesion: 0.22
Nodes (12): authApi, API_BASE_URL, ApiError, getStoredToken(), request(), upload(), DEFAULT_PAPER_TEMPLATE_ID, examApi (+4 more)

### Community 57 - "OutboxDeliveryException"
Cohesion: 0.15
Nodes (7): Kind, ALREADY_AT_TARGET, BUSINESS_REJECTED, RETRYABLE, OutboxDeliveryException, OutboxRoute, OutboxRoute

### Community 58 - ".sign"
Cohesion: 0.15
Nodes (3): HttpIdentityClient, HttpResultClient, HttpSubmissionReviewClient

### Community 61 - "UserLookupControllerTest"
Cohesion: 0.19
Nodes (5): UserLookupController, UserLookupItem, UserLookupRequest, UserLookupResponse, UserLookupControllerTest

### Community 62 - "org.springframework.boot.autoconfigure.SpringBootApplication"
Cohesion: 0.20
Nodes (5): ApiGatewayApplication, ExamGradingServiceApplication, IdentityServiceApplication, ResultReviewServiceApplication, SubmissionServiceApplication

### Community 66 - "storage"
Cohesion: 0.11
Nodes (17): app, storage, password, url, username, enabled, spring, datasource (+9 more)

### Community 68 - "org.springframework.context.annotation.Configuration"
Cohesion: 0.15
Nodes (5): ClockConfig, BootstrapAdmin, RetentionConfig, ClockConfig, HttpClientConfig

### Community 69 - "RubricFileStorage"
Cohesion: 0.20
Nodes (5): RubricStorageConfig, AccessTicket, RubricFileStorage, UploadTicket, RubricStorageProperties

### Community 70 - ".saveScores"
Cohesion: 0.29
Nodes (4): SaveQuestionScoreRequest, CriterionScore, QuestionScore, SaveScoresRequest

### Community 71 - "UserRole"
Cohesion: 0.16
Nodes (6): UserRole, COUNCIL, EXAM_OFFICE, GRADER, UserResponse, IdentityAuthServiceTest

### Community 73 - "OutboxMessage"
Cohesion: 0.17
Nodes (5): IdempotentConsumer, InMemoryOutbox, OutboxMessage, OutboxPublisher, OutboxRelay

### Community 74 - "ReplayGuard"
Cohesion: 0.17
Nodes (6): InMemoryReplayGuard, InternalRequestVerifier, ReplayGuard, ServiceRequestVerifier, SignedUserContext, FoundationPrimitivesTest

### Community 75 - "build_rubric_docx.py"
Cohesion: 0.18
Nodes (7): base_table(), put(), row(), set_cell_margins(), set_cell_shading(), set_no_split(), set_repeat_table_header()

### Community 76 - ".register"
Cohesion: 0.17
Nodes (4): GraderRegistrationRequest, RegisterUserRequest, UserCredentialsResponse, DuplicateUserException

### Community 77 - "SchedulerJobsIT.java"
Cohesion: 0.14
Nodes (4): PseudonymRequest, PseudonymResponse, SubmissionIdentity, AnonymizeJobMessage

### Community 78 - "PaperTemplateController"
Cohesion: 0.28
Nodes (5): PageInfo, PaperTemplateController, TypeReference<>, TypeReference<>, TypeReference<>

### Community 83 - "args"
Cohesion: 0.23
Nodes (14): build, SERVICE, args, context, dockerfile, postgres-exam-grading, build, depends_on (+6 more)

### Community 85 - "services"
Cohesion: 0.17
Nodes (13): minio, condition, depends_on, entrypoint, image, restart, depends_on, entrypoint (+5 more)

### Community 90 - "IdempotencyRecord"
Cohesion: 0.36
Nodes (4): IdempotencyExecutor, IdempotencyRecord, IdempotencyStore, InMemoryIdempotencyStore

### Community 91 - "useExamWorkspace.js"
Cohesion: 0.35
Nodes (10): readEventStream(), getTokenRole(), listAllSubmissions(), toAssignedPapers(), toItems(), toWorkspaceRole(), useExamWorkspace(), withCouncilScores() (+2 more)

### Community 102 - "spring"
Cohesion: 0.20
Nodes (9): password, url, username, enabled, addresses, spring, datasource, flyway (+1 more)

### Community 103 - "environment"
Cohesion: 0.22
Nodes (9): environment, EXAM_GRADING_URL, IDENTITY_URL, JWT_JWKS_URI, MAX_PDF_BYTES, RESULT_REVIEW_URL, S3_UPSTREAM_HOST, STORAGE_RATE_LIMIT_PER_MINUTE (+1 more)

### Community 104 - "minio"
Cohesion: 0.22
Nodes (9): MINIO_ROOT_PASSWORD, MINIO_ROOT_USER, command, environment, healthcheck, image, ports, volumes (+1 more)

### Community 105 - "HttpSubmissionClient"
Cohesion: 0.33
Nodes (3): HttpSubmissionClient, ParameterizedTypeReference<Map<String, Object>>, ParameterizedTypeReference<Map<String, Object>>

### Community 111 - "volumes"
Cohesion: 0.25
Nodes (7): volumes, exam-grading-data, identity-data, minio-data, rabbitmq-data, result-review-data, submission-data

### Community 112 - "rabbitmq"
Cohesion: 0.25
Nodes (8): RABBITMQ_DEFAULT_PASS, RABBITMQ_DEFAULT_USER, environment, healthcheck, image, ports, volumes, rabbitmq

### Community 113 - "datasource"
Cohesion: 0.25
Nodes (7): password, url, username, enabled, spring, datasource, flyway

### Community 114 - "api.js"
Cohesion: 0.32
Nodes (5): api(), API_BASE_URL, ApiError, gradingApi, upload()

### Community 115 - "datasource"
Cohesion: 0.25
Nodes (7): password, url, username, enabled, spring, datasource, flyway

### Community 117 - "datasource"
Cohesion: 0.25
Nodes (7): password, url, username, enabled, spring, datasource, flyway

### Community 118 - "storage"
Cohesion: 0.25
Nodes (8): storage, access-key, anonymized-bucket, bucket, endpoint, mode, region, secret-key

### Community 119 - "POSTGRES_DB"
Cohesion: 0.57
Nodes (7): POSTGRES_DB, POSTGRES_PASSWORD, POSTGRES_USER, environment, environment, environment, environment

### Community 121 - "jobs"
Cohesion: 0.29
Nodes (7): jobs, orphan-cleanup-cron, orphan-grace-minutes, pool-size, reconcile-cron, reconcile-stale-minutes, upload-cleanup-cron

### Community 122 - "spring"
Cohesion: 0.29
Nodes (7): spring, application.name, flyway.enabled, jpa.hibernate.ddl-auto, rabbitmq.addresses, rabbitmq.publisher-confirm-type, rabbitmq.publisher-returns

### Community 123 - "submission-service"
Cohesion: 0.33
Nodes (6): postgres-submission, rabbitmq, condition, condition, submission-service, depends_on

### Community 124 - "services"
Cohesion: 0.33
Nodes (5): ports, ports, services, minio, postgres-submission

### Community 126 - ".oxlintrc.json"
Cohesion: 0.33
Nodes (5): plugins, rules, react/only-export-components, react/rules-of-hooks, $schema

### Community 128 - "submission-service/src/main/resources/application.yml"
Cohesion: 0.33
Nodes (5): app.internal.hmac-secret, logging.level.vn.edu.examgrading.submission, management.endpoints.web.exposure.include, result-review.base-url, server.port

### Community 129 - "app"
Cohesion: 0.33
Nodes (6): app, upload, gateway-base, max-pdf-bytes, size-tolerance-bytes, ttl-minutes

### Community 130 - "pdf"
Cohesion: 0.33
Nodes (6): pdf, job-timeout-seconds, max-page-points, max-render-pixels, min-render-dpi, render-dpi

### Community 131 - "preview"
Cohesion: 0.33
Nodes (6): preview, max-concurrency, max-dpi, min-dpi, rate-limit-per-minute, timeout-seconds

### Community 132 - "healthcheck"
Cohesion: 0.40
Nodes (5): postgres-identity, depends_on, healthcheck, condition, identity-service

### Community 133 - "ExamStatus"
Cohesion: 0.40
Nodes (4): ExamStatus, ACTIVE, CLOSED, DRAFT

### Community 135 - "ReviewStatus"
Cohesion: 0.40
Nodes (4): ReviewStatus, ACTION_AUTHORIZED, OPEN, RESOLVED

### Community 137 - "datasource"
Cohesion: 0.50
Nodes (4): password, url, username, datasource

### Community 139 - "depends_on"
Cohesion: 0.67
Nodes (3): depends_on, minio-init, condition

## Knowledge Gaps
- **25 isolated node(s):** `ACTIVE`, `CLOSED`, `DRAFT`, `ACTION_AUTHORIZED`, `OPEN` (+20 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 591 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **74 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Override` connect `Override` to `org.springframework.jdbc.core.JdbcTemplate`, `SubmissionRepositoryMarker`, `SchedulerJobsIT`, `DocxRubricParserTest.java`, `InternalSubmissionControllerTest`, `.processValidateJob`, `SubmissionUploadServiceImplTest`, `.completeReplacement`, `.filter`, `Submission`, `examgrading/config/OutboxConfig.java`, `JdbcSubmissionRepository`, `AssignmentService`, `AnonymizationPreviewService`, `OutboxRelayIT`, `OutboxEventRecord`, `.sign`, `MaskRegions`, `.init`, `OutboxDeliveryException`, `.sign`, `JdbcOutboxRelayTest`, `config/RequestLoggingFilter.java`, `OutboxMessage`, `ReplayGuard`, `HttpReviewClient`, `IdempotencyRecord`, `JdbcProcessingJobRepository`, `CorrelationIdFilter.java`, `.singleReviewAssign_rejectsUnauthorizedReview`, `HttpSubmissionClient`, `InternalPathNotFoundFilter`, `JdbcFinalResultRepository`, `HttpIdentityExportClient`?**
  _High betweenness centrality (0.058) - this node is a cross-community bridge._
- **What connects `ACTIVE`, `CLOSED`, `DRAFT` to the rest of the system?**
  _25 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.springframework.http.ResponseEntity` be split into smaller, more focused modules?**
  _Cohesion score 0.05513612445664608 - nodes in this community are weakly interconnected._
- **Why does `PurgeClient` connect `org.springframework.jdbc.core.JdbcTemplate` to `.finalize`, `SubmissionRepositoryMarker`, `uuid`, `examgrading/config/OutboxConfig.java`, `InternalReviewController`, `ExportService`, `org.springframework.stereotype.Component`, `RetentionSchedulerIT`, `ReviewFlowIT`, `.sign`, `org.junit.jupiter.api.BeforeEach`, `ReviewController`, `.createReview`, `ReviewControllerTest`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `org.springframework.jdbc.core.JdbcTemplate` be split into smaller, more focused modules?**
  _Cohesion score 0.06067845198279981 - nodes in this community are weakly interconnected._
- **Why does `SubmissionUploadServiceImpl` connect `Submission` to `org.springframework.jdbc.core.JdbcTemplate`, `SubmissionRepositoryMarker`, `DocxRubricParserTest.java`, `SubmissionUploadServiceImplTest`, `.completeReplacement`, `SubmissionPublicApiIT`, `.init`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **Should `SubmissionRepositoryMarker` be split into smaller, more focused modules?**
  _Cohesion score 0.0845250255362615 - nodes in this community are weakly interconnected._
# OpenAPI contracts

Place one public contract per bounded service here (`identity.yaml`, `submission.yaml`, `exam-grading.yaml`, `result-review.yaml`). Internal endpoints remain in the owning service contract under `/internal/**`; the gateway must never route them.

Start with the [API documentation guide](../../API_DOCUMENTATION.md) for base URLs, authentication, roles and integration flows. The gateway contract is `gateway.yaml`; use the service contracts for ownership-level details.

The source contract is `../../specification/source/05-api-contracts-ver-final.md`, amended by `../../specification/10-implementation-spec.md`.

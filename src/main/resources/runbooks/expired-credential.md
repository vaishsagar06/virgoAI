# Source API credential expired

## Summary
The {{job}} job was rejected by its source API with HTTP {{httpStatus}} ({{sourceErrorDetail}}). Nothing was loaded, so the job is safe to rerun once the credential is renewed.

## Fix steps
1. Renew the API credential for the {{job}} source in the secret store. In this demo: `POST /faults/accounts-expired-credential/off`.
2. Rerun the job: `POST /jobs/{{job}}/run`.

## Verify
1. The new run shows SUCCEEDED in `GET /runs`.
2. `GET /target/{{job}}/count` matches the records the new run read.

## Escalate if
- The rerun is rejected with 401 or 403 again: the renewed credential lacks access. Escalate to the owner of the source system.

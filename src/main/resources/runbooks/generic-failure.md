# Job failed: cause not recognised

## Summary
The {{job}} job failed at {{failedStep}}: {{errorShort}}. The rules could not confirm that a rerun is safe: {{verdictReason}}

## Fix steps
1. Do not rerun the job until the cause is understood.
2. Read the evidence lines attached to this ticket and the run's record in `GET /runs`.
3. Assign to the developer who owns the {{job}} job.

## Verify
1. After the fix, the next run shows SUCCEEDED in `GET /runs`.

## Escalate if
- Nobody can explain the failure within one business day: escalate to the pipeline's engineering lead.

# Connect a project GitHub repository to NeuroForge Nexus

NeuroForge Nexus does not need to be added as a GitHub collaborator. The repository owner or an authorized DevOps administrator configures the workflow and stores the webhook secret in that repository.

## What is required

1. The project must have its GitHub repository URL saved in NeuroForge Nexus.
2. The repository owner adds a GitHub Actions workflow to that repository.
3. In the repository, open **Settings → Secrets and variables → Actions → New repository secret**.
4. Create a secret named `NEUROFORGE_CICD_SECRET`. Its value must exactly match the `CICD_WEBHOOK_SECRET` environment variable configured on the NeuroForge Nexus backend. Never put the value in source code or commit it.
5. Ensure the hosted NeuroForge Nexus backend is reachable at `https://neuro-forge-nexus.onrender.com`.

## Workflow for the College Event Management System repository

The current College Event Management System repository contains a static website (`index.html`, `style.css`, and `script.js`). This workflow checks that the required files exist and that the JavaScript parses. It reports each run to NeuroForge Nexus.

Save this as `.github/workflows/neuroforge-ci.yml` in the project's repository:

```yaml
name: NeuroForge Project CI

on:
  push:
    branches: ["main"]
  pull_request:
    branches: ["main"]
  workflow_dispatch:

permissions:
  contents: read

jobs:
  build-and-report:
    runs-on: ubuntu-latest
    steps:
      - name: Report build started
        id: report_start
        env:
          CICD_SECRET: ${{ secrets.NEUROFORGE_CICD_SECRET }}
          WORKFLOW_NAME: ${{ github.workflow }}
          REPOSITORY: ${{ github.repository }}
          BRANCH: ${{ github.head_ref || github.ref_name }}
          COMMIT_SHA: ${{ github.sha }}
          RUN_ID: ${{ github.run_id }}
          RUN_ATTEMPT: ${{ github.run_attempt }}
          TRIGGER_EVENT: ${{ github.event_name }}
          RUN_URL: ${{ github.server_url }}/${{ github.repository }}/actions/runs/${{ github.run_id }}
          STARTED_AT: ${{ github.run_started_at }}
        run: |
          jq -n \
            --arg workflowName "$WORKFLOW_NAME" \
            --arg repository "$REPOSITORY" \
            --arg branch "$BRANCH" \
            --arg commitSha "$COMMIT_SHA" \
            --argjson runId "$RUN_ID" \
            --argjson runAttempt "$RUN_ATTEMPT" \
            --arg triggerEvent "$TRIGGER_EVENT" \
            --arg runUrl "$RUN_URL" \
            --arg startedAt "$STARTED_AT" \
            '{workflowName:$workflowName,repository:$repository,branch:$branch,commitSha:$commitSha,runId:$runId,runAttempt:$runAttempt,triggerEvent:$triggerEvent,runUrl:$runUrl,startedAt:$startedAt}' > start.json
          curl --fail-with-body --silent --show-error \
            -X POST "https://neuro-forge-nexus.onrender.com/api/cicd/builds/start" \
            -H "Content-Type: application/json" \
            -H "X-CICD-SECRET: $CICD_SECRET" \
            --data-binary @start.json

      - name: Checkout source
        uses: actions/checkout@v4

      - name: Validate project files and JavaScript
        id: quality
        run: |
          test -s index.html
          test -s style.css
          test -s script.js
          node --check script.js

      - name: Report build completion
        if: always() && steps.report_start.outcome == 'success'
        env:
          CICD_SECRET: ${{ secrets.NEUROFORGE_CICD_SECRET }}
          REPOSITORY: ${{ github.repository }}
          RUN_ID: ${{ github.run_id }}
          RUN_ATTEMPT: ${{ github.run_attempt }}
          JOB_STATUS: ${{ job.status }}
          QUALITY_OUTCOME: ${{ steps.quality.outcome }}
        run: |
          if [ "$JOB_STATUS" = "cancelled" ]; then
            BUILD_STATUS="CANCELLED"
          elif [ "$QUALITY_OUTCOME" = "success" ]; then
            BUILD_STATUS="SUCCESS"
          else
            BUILD_STATUS="FAILURE"
          fi
          COMPLETED_AT="$(date -u +'%Y-%m-%dT%H:%M:%SZ')"
          ERROR_SUMMARY=""
          if [ "$BUILD_STATUS" = "FAILURE" ]; then
            ERROR_SUMMARY="Project file validation or JavaScript syntax check failed."
          fi
          jq -n \
            --arg repository "$REPOSITORY" \
            --argjson runId "$RUN_ID" \
            --argjson runAttempt "$RUN_ATTEMPT" \
            --arg status "$BUILD_STATUS" \
            --arg completedAt "$COMPLETED_AT" \
            --arg errorSummary "$ERROR_SUMMARY" \
            '{repository:$repository,runId:$runId,runAttempt:$runAttempt,status:$status,completedAt:$completedAt,errorSummary:$errorSummary}' > complete.json
          curl --fail-with-body --silent --show-error \
            -X POST "https://neuro-forge-nexus.onrender.com/api/cicd/builds/complete" \
            -H "Content-Type: application/json" \
            -H "X-CICD-SECRET: $CICD_SECRET" \
            --data-binary @complete.json
```

## Expected result

After the workflow runs, a build record should appear in **NeuroForge Nexus → Build status**, grouped under the project whose repository URL matches the GitHub `owner/repository` value. The DevOps Engineer sees projects assigned to them.

Project lifecycle status (Planned/Active/Completed), CI build status (Running/Success/Failure/Cancelled), and deployment status are separate. This workflow reports CI build status only; it does not claim that the application has been deployed.

## Notes

- The repository owner must add the workflow and repository secret. NeuroForge Nexus cannot read or create GitHub repository secrets.
- If the callback receives HTTP 401, the secret does not match or the backend secret is not configured.
- If the workflow cannot reach the backend, check the Render backend service and its logs.
- This sample is appropriate for the current static HTML/CSS/JavaScript project. Replace the quality-check step with the project's real build and test commands when its technology stack changes.

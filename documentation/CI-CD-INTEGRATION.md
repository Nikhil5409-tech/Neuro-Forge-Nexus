# Automatic project CI/CD provisioning

NeuroForge Nexus configures CI for a project repository when an administrator creates the project with a GitHub repository URL. The repository owner does not need to add a workflow file or copy the CI/CD secret manually.

## What happens during project creation

1. The Admin submits the project details and an existing GitHub repository URL.
2. The project is committed to the Nexus database first.
3. After the database transaction commits, Nexus authenticates with its configured GitHub App.
4. Nexus derives a unique callback secret for that repository from the backend-only `CICD_WEBHOOK_SECRET` master key, then writes the derived value as the encrypted `NEUROFORGE_CICD_SECRET` Actions secret using GitHub's repository public key and libsodium sealed-box encryption.
5. Nexus creates or updates `.github/workflows/neuroforge-ci.yml`.
6. The project CI provisioning status is saved as `CONFIGURED` or `FAILED`. A GitHub provisioning failure does not roll back or delete the project.
7. On the next push, pull request, or manual workflow dispatch, GitHub Actions builds/tests the project and reports its run status to Nexus.

## Supported repository layouts

The managed workflow currently recognizes these root-level project types:

- Maven projects containing `pom.xml`: runs `mvn verify` using Java 21.
- Node projects containing `package.json`: installs dependencies, runs the optional build script, and runs the optional test script using Node 20.
- Static websites containing `index.html`: checks the HTML file and, when present, CSS and JavaScript files (including `node --check script.js`).

Repositories with none of these root-level project descriptors fail validation. Projects with build files in a nested subdirectory need a workflow tailored to that repository layout.

## SonarQube Cloud code quality analysis

The managed workflow includes an optional SonarQube Cloud scan after build, test, and static-site validation. Enable it separately in each project repository using the repository Actions variable `SONAR_ENABLED=true`.

Configure these repository Actions variables:

- `SONAR_ENABLED`: `true`
- `SONAR_ORGANIZATION`: the SonarQube Cloud organization key.
- `SONAR_PROJECT_KEY`: the exact project key shown by SonarQube Cloud for this repository.

Configure these repository Actions secrets:

- `SONAR_HOST_URL`: `https://sonarcloud.io`
- `SONAR_TOKEN`: an analysis token generated in SonarQube Cloud.

Add variables and secrets under **GitHub repository → Settings → Secrets and variables → Actions**. Do not put tokens in the workflow file, project source, or backend environment. The workflow passes the organization and project keys to the scanner and waits for the Quality Gate result. A failed scan or Quality Gate fails the CI run.

The scanner configuration is language-neutral and supports the managed workflow's Maven, Node, and static website repositories. It does not force Java bytecode settings on JavaScript/HTML-only projects.

Existing repositories must be re-provisioned through the Admin-only CI provisioning action after this workflow change is merged. The repository variables and secrets must be configured before the next enabled analysis run. Each SonarQube Cloud project must already exist and its configured project key must match `SONAR_PROJECT_KEY`.
## Required backend configuration

The hosted backend must have these environment variables configured:

- `GITHUB_APP_ID`
- `GITHUB_INSTALLATION_ID`
- `GITHUB_PRIVATE_KEY`
- `CICD_WEBHOOK_SECRET`

Keep all values in the backend host's secret environment configuration. In particular, `CICD_WEBHOOK_SECRET` is the master key used to derive repository-specific callback secrets. Never commit it to source control or paste it into project repositories.

## GitHub App permissions

The GitHub App must be installed on each project repository and have:

- Contents: Read and write
- Workflows: Read and write
- Actions: Read and write
- Metadata: Read-only

Nexus does not need to be added as a GitHub collaborator. It uses the installation token from the existing GitHub App.

## Workflow ownership and safety

Nexus manages only `.github/workflows/neuroforge-ci.yml`. It creates the file if it does not exist. If a file already exists at that path and does not contain the Nexus management marker, provisioning stops rather than overwriting an unrelated workflow.

The Actions secret is encrypted for GitHub's repository public key before it is sent to GitHub. The backend master secret is never copied to a project repository. Each repository receives a different derived callback secret, so a compromised project repository cannot forge build callbacks for another project. The plaintext derived secret is not written to the workflow file.

## Project and CI status are separate

Project lifecycle status (Planned/Active/Completed), CI provisioning status (Not configured/Pending/Configured/Failed), build status (Running/Success/Failure/Cancelled), and deployment status are separate values. This CI workflow reports build status only; it does not deploy the application.

## Provisioning API

Administrators can retry provisioning for a saved project using:

`POST /api/projects/{projectId}/ci/provision`

The endpoint reads the repository URL already saved on that project, runs the same safe provisioning process, and updates its CI provisioning status. It is Admin-only.

The lower-level repository provisioning endpoint is also available for repository verification/integration diagnostics:

`POST /api/cicd/github/provision`

Request body:

```json
{
  "repositoryUrl": "https://github.com/owner/repository"
}
```

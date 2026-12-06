# GitHub Team Workflow

## Initial repository setup

1. Keep the existing protected `main` branch.
2. Upload this clean project tree into the existing repository clone; do not replace or commit a local `.env`.
3. Check `git status` and confirm there are no secrets, `target/`, or IDE files.
4. Create a feature branch for shared setup changes and open a PR.
5. Require one teammate approval and passing CI before merge.

## Every teammate

```powershell
git switch main
git pull origin main
git switch -c feature/<module>-<short-description>
```

Implement the assigned work, run:

```powershell
.\mvnw.cmd -B clean verify
```

Then commit and push:

```powershell
git add .
git commit -m "Describe the change"
git push -u origin feature/<module>-<short-description>
```

Open a PR targeting `main`. Do not push directly to `main`.

## Shared-file changes

Coordinate changes to `pom.xml`, `application.properties`, `docker-compose.yml`, `.github/workflows/ci.yml`, `docs/design/database-ownership.md`, and `com.paylink.shared.*` with the Integration Lead before editing. If two PRs need the same shared file, agree on one owner/sequence instead of resolving conflicting versions independently.

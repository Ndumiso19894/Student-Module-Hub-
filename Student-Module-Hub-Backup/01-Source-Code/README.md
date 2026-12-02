# Source-code backup

## Files

- `student-module-hub-all-refs.bundle` — complete Git bundle with all 24 refs: every branch,
  `main`, pull-request refs and full history. `git bundle verify` passed at export time.
- `student-module-hub-main-20bd500.tar.gz` — working-tree archive of authoritative `main` commit
  `20bd5000640cb24ed2b7b0fdd769f00b93cfe3b8`, including the directory structure, Gradle files,
  Android manifest/resources, generated imagery, workflows, documentation, migrations and Edge
  Function source.
- `repository-refs.txt` — every ref and commit in the bundle.
- `git-log.txt` — commit history at backup time.

## Restore

```sh
git clone student-module-hub-all-refs.bundle Student-Module-Hub
cd Student-Module-Hub
git checkout main
git rev-parse HEAD   # must print 20bd5000640cb24ed2b7b0fdd769f00b93cfe3b8
```

Or extract the source archive directly:

```sh
tar -xzf student-module-hub-main-20bd500.tar.gz
```

The bundle was created from a fresh `git clone --mirror` of
`https://github.com/Ndumiso19894/Student-Module-Hub-` on 2026-12-02 UTC. It includes the temporary
disaster-recovery export branch used for this backup; that branch is not production source. The
`main` ref is authoritative.

## Build note

The repository does not contain `gradle/wrapper/gradle-wrapper.jar`. Restore the standard Gradle
wrapper JAR or use Gradle 8.9 directly, as the GitHub Actions workflows do. JDK 17 and Android SDK
platform 35 are required.

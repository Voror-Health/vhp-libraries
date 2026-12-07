# org.endeavourhealth.common:postgres:1.10-SNAPSHOT (binary only)

**No longer used by any app in this workspace.** vhp-sftpreader used it only for its legacy PostgreSQL data layer,
which was removed (the SFTP Reader DB is MySQL). It is kept here in case HL7Receiver, which also depends on it, is ported.

There is no source for this library anywhere on disk (GithubBackup, GithubBackup2, OpenCode), and it was not in `.m2`.
These classes were taken unchanged from the shaded SFTP Reader jar
`D:\GithubBackup2\SFTPReader\src\sftpreader\target\sftpreader-1.0-SNAPSHOT.jar` (built 2026-11-09). That jar
embeds the library's own `META-INF/maven/org.endeavourhealth.common/postgres/pom.properties`, dated 2021-06-07,
i.e. the published Endeavour artifact. The pom here is the one from inside that jar.

- `postgres-1.10-SNAPSHOT.jar`: the 10 classes plus the maven metadata (Java 8 bytecode)
- `postgres-1.10-SNAPSHOT.pom`: its pom (depends on postgresql, commons-lang3, logback-classic)

Install into `.m2` once (any JDK):

```bash
mvn install:install-file -Dfile=postgres-1.10-SNAPSHOT.jar -DpomFile=postgres-1.10-SNAPSHOT.pom
```

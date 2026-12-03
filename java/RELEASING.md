# Releasing to Maven Central

Two things cannot be automated here and need a human once.

## 1. Claim the namespace (once)

groupId **`io.github.liurongchen1`** was chosen because it verifies through
GitHub OAuth in minutes. A company-domain groupId (`com.hongyun`) would require
DNS control of that domain, which this machine cannot demonstrate.

1. Sign in at <https://central.sonatype.com> with the GitHub account that owns
   the repository.
2. **Add Namespace** → `io.github.liurongchen1` → verify via GitHub.
3. **Generate User Token** and copy the username/password pair.

Put the token in `~/.m2/settings.xml`:

```xml
<settings>
  <servers>
    <server>
      <id>central</id>
      <username>TOKEN_USERNAME</username>
      <password>TOKEN_PASSWORD</password>
    </server>
  </servers>
</settings>
```

## 2. Install GnuPG and create a signing key (once)

Maven Central rejects unsigned artifacts.

```bash
brew install gnupg
gpg --gen-key          # RSA 4096, no expiry, real name and email
gpg --list-secret-keys --keyid-format LONG
gpg --keyserver keyserver.ubuntu.com --send-keys <KEY_ID>
```

> On this machine `brew install gnupg` stalled for several minutes and was
> interrupted; install it manually before the first release.

## 3. Release

```bash
cd java
mvn -Prelease clean deploy
```

`autoPublish=false` means the bundle lands in the Sonatype portal as a **draft**.
Open <https://central.sonatype.com/publishing>, review it, then publish. First
releases take a few hours to appear on Maven Central.

## What gets published

- `shenlun-forge-0.1.0.jar`
- `-sources.jar` and `-javadoc.jar` (required by Central)
- `.pom`
- `.asc` signatures for each

## Versioning

| Version | Content |
|---|---|
| 0.1.0 | rule-based `simple` strategy, contract-aligned with Python |
| 0.2.0 | `acs` pipeline (analyzer / processor / formatter) |

## Pre-release checklist

- [ ] `mvn test` green (15 tests)
- [ ] `python java/tools/generate_contract_vectors.py` regenerated and committed
- [ ] version bumped in `pom.xml` (and nowhere else — it is the single source)
- [ ] GPG key published to a keyserver
- [ ] Sonatype token in `~/.m2/settings.xml`

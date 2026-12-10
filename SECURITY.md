# Security

Report suspected path traversal, resource-budget bypass, unsafe profile parsing, or another vulnerability privately through this repository's GitHub security reporting when available. Otherwise email `mannie@inherent.design` with a minimal reproduction and affected source/artifact identity. Do not send credentials, private worlds, or unrelated personal data.

Profiles are bounded declarative resources. They must not fetch URLs, load arbitrary Java classes, or escape an admitted local root. [Dependency guidance](docs/developers/dependencies.md#toolchains-and-configured-security) describes the configured scanner scope; it does not certify the whole game installation.

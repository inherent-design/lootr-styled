# Security

Report suspected path traversal, resource-budget bypass, unsafe profile parsing, or another vulnerability privately through GitHub security reporting for this repository when available. Otherwise email `mannie@inherent.design` with a minimal reproduction and the affected source revision or artifact.

Do not send credentials, private worlds, or unrelated personal data.

Profiles are bounded declarative resources. They must not fetch URLs, load arbitrary Java classes, or access paths outside the allowed local root.

[Dependency guidance](docs/developers/dependencies.md#toolchains-and-configured-security) describes the configured scanner scope; the complete game installation is outside that scope.

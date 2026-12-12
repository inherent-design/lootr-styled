# Contributing

Start with [Development](docs/developers/development.md), then the relevant guide in the [documentation index](README.md#further-reading-and-participation).

Keep changes focused and preserve native gameplay, client isolation, independent Models/Artwork choices, and optional-resource boundaries. [AGENTS.md](AGENTS.md) records repository working rules.

Use the pinned wrapper and toolchains. Check the behavior you changed and record the inputs, artifacts, results, and limitations. Parser tests, model proofs, packaged checks, native execution, and visual review establish different things.

Include a negative case when failure could otherwise be silent; editorial changes do not need an unrelated full native matrix.

For documentation and interface copy, follow [interface writing](docs/developers/interface.md) for wording and [runtime admission](docs/developers/runtime-admission.md) for dependency changes. Preserve machine IDs, serialization, exact engineering hashes, and meaningful version bounds. Public artifacts are immutable; dependency metadata and guards change coherently in a new selected release.

Use conventional commits and proportionate descriptions. Keep Markdown unwrapped and formatted by the repository tools.

Do not commit personal paths/state, worlds, private runs, credentials, or copied donor content. Artwork needs provenance and applicable permission under [NOTICE](NOTICE). Report vulnerabilities through [Security](SECURITY.md).

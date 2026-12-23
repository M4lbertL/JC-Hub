# GitHub workflow · one private repository

## First upload
1. Make a private repository on GitHub (suggested name JC-Hub); if an existing repository contains work, use that instead and retain its history. Do not initialize a new repository over an existing remote.
2. Extract the source ZIP. Its root contains the Gradle project, README and AGENTS.md. Keep the tools and games ZIPs outside that working tree. The source ZIP excludes the historical nested Stage 6 source checkpoint (still in the original 0.6.0 source distribution); all current source modules and tests are preserved.
3. Authenticate through GitHub CLI on an authorized PC using `gh auth login`, never paste a password/token into chat. Verify `gh auth status` and `gh repo view OWNER/JC-Hub --json nameWithOwner,isPrivate,defaultBranchRef`. The intended remote must be private.
4. Clone the intended repository, inspect existing files, branch and any history. For an empty repo, copy the extracted source tree into the clone, not the ZIP itself. For an existing repo compare and merge intentionally, preserving newer work. Review `git status --short`, `git diff` and staged paths before commit. Use `git add` on reviewed files, `git commit -m "JC Hub source snapshot 2026-12-23"`, and normal `git push` to the agreed branch (use `git push -u origin main` only if the branch really is main). No force-push.
5. In Releases create two versioned releases (draft initially): `jc-hub-snapshot-2026-12-23-tools` and `jc-hub-snapshot-2026-12-23-games`. Target the actual reviewed commit. Upload individual extracted APK files plus their release-manifest.json and SHA256SUMS.txt; alternatively attach the whole corresponding ZIP as an extra offline archive. The tools pack also includes the Documents test ZIP and report. Check all uploads and then publish. Label older APKs as archived and the experimental Flip District as alternative, not an update recommendation.
6. Record the repo URL, actual commit SHA, and release links. Keep the original signing key in secure private backup storage; the source does not contain it.

## Future AI-assisted updates
Say: “Continue JC Hub from https://github.com/OWNER/JC-Hub. Read AGENTS.md and current remote source. Only change [module]. When validated, upload to GitHub.”
The assistant needs authorized repository/network access in the active session; a private URL alone is not authorization. If unavailable, provide the patch/ZIP and manual upload directions. Do not assume prior chat credentials persist.
- Fetch remote branches/tags; inspect the latest source/version and confirm scope.
- Work on a new branch if requested; preserve newer commits and unrelated apps. Test locally.
- Update module release notes/catalog; verify package, version and signer, record SHA-256. Use only synthetic fixtures.
- After explicit upload instruction, commit reviewed changes and push normally. Create a module-specific tag (e.g. `jc-documents-v0.6.1`) and attach only that release's new APKs. Check no tag exists first; never overwrite or delete releases without separate approval.
- Report URL, commit/tag, file names and validation. Next session starts by cloning/fetching that URL and reading AGENTS.md, not by guessing which historical Library ZIP is latest.

## Release files and verification
Git tracks editable source. GitHub Releases holds APKs, test fixtures and release archives. Do not put APKs or source ZIPs into Git history. GitHub limits each release asset to under 2 GiB; it is not unlimited general-purpose storage. Keep independent offline backups.
Verify an extracted release pack from the repository:
```sh
python scripts/verify_release.py /path/to/extracted/tools
python scripts/verify_release.py /path/to/extracted/games
```
This validates sizes, SHA-256 and inventory consistency, not Android runtime behavior. To check signature independently use SDK `apksigner verify --print-certs APK`. Expected original signer: c005caad35587708ab9f4ee0f93d0d30f56044e42c5cb30e1baf5d423b76ccd0.
For private repos, APK links require authorized access. Hub's embedded update/download behavior was not changed in this packaging pass.

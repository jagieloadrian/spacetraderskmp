# Publishing

The workflows do the building. These steps need the owner of the repository. Do them in this order.

## 1. Push the branch and open a pull request

```bash
git push -u origin feature-14/roadmap
```

Open the link that `git push` prints and create a pull request to `main`. The pull request starts these jobs of
`build.yml`:

| Job | What it proves |
|-----|----------------|
| `build` (three modules) | Code style, tests and the build. Reports are attached to the run as artifacts. |
| `local-game` | The images build, the zip for players is packed, the game starts from it, runs a bot and keeps the progress after a restart. |

Open the "Actions" tab and wait until all jobs are green. The jobs `image` and `pages` are skipped in a pull request.

The same check works on your computer. It uses port 8099 and its own project name, so it does not touch your game:

```bash
.devops/local-compose/build.sh
.devops/local-compose/smoke-test.sh .devops/local-compose
```

## 2. Decide about the web page

Skip this step if the web UI should not be on GitHub Pages. The local edition does not need it.

The page needs a service that is reachable from the internet and an OIDC provider. In the repository open
"Settings", "Secrets and variables", "Actions", "Variables" and add:

| Variable | Example |
|----------|---------|
| `BACKEND_URL` | `https://spacetraders.example.com` |
| `OIDC_ISSUER` | `https://auth.example.com/application/o/spacetraders/` |
| `OIDC_CLIENT_ID` | `spacetraders-ui` |

Then open "Settings", "Pages" and set the source to "GitHub Actions". Add the origin of the page to
`CORS_ALLOWED_ORIGINS` of the service, and the address of the page to the redirect addresses of the OIDC provider.

Without `BACKEND_URL` the job `pages` is skipped. With `BACKEND_URL` but without the other two it stops with a message.

## 3. Merge to `main`

The merge publishes the image `spacetraders-service:main-<time>-<commit>` and, after step 2, the web page.

## 4. Release

```bash
git switch main && git pull
git tag v1.0.0 && git push origin v1.0.0
```

Use a number from `1.0.0` up, because the macOS package rejects a version that starts with 0.

`release.yml` publishes three images and a GitHub Release with these files:

| File | Content |
|------|---------|
| `space-traders-game.zip` | The game for players: `start.bat`, `start.sh`, stop scripts, `README.txt` in Polish and English. |
| `compose.yaml`, `compose.official.yaml` | The same without scripts, for the own and for the official server. |
| `.msi`, `.dmg`, `.deb` | Desktop window for a running game. |

The text above the list of changes comes from `.devops/release/notes.md`. The last job, `quickstart`, downloads the zip from the
release and starts the game without signing in to the registry.

The first time `quickstart` fails, because new GHCR packages are private. For `spacetraders-local` and
`spacetraders-server`:

1. Open your GitHub profile, "Packages", and choose the package.
2. Open "Package settings", "Change visibility" and choose "Public". This cannot be undone.
3. In the run of the release choose "Re-run failed jobs".

When `quickstart` is green, the [instructions for players](../README.md#i-want-to-play) work for everybody.

## When something fails

| Message | What to do |
|---------|------------|
| `Set the repository variables OIDC_ISSUER and OIDC_CLIENT_ID` | Step 2. |
| `Make the packages ... public` | Step 4. |
| `denied: permission_denied` while an image is pushed | In the package settings, "Manage Actions access", give this repository the role "Write". |
| The job `pages` stops at the deployment | Set the Pages source to "GitHub Actions". |

A wrong release can be removed with `gh release delete v1.0.0 --cleanup-tag` or on the page of the release. Then create
the next tag instead of using the same number again, because others may already have the old images.

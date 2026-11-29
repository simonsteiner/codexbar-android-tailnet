# CodexBar Android (tailnet edition)

A fork of [hyunnnchoi/CodexBar-android](https://github.com/hyunnnchoi/CodexBar-android) that gets its
data from **your own CodexBar host over Tailscale** instead of calling provider APIs from the phone.

Pairs with [codexbar-tailnet-pwa](https://github.com/simonsteiner/codexbar-tailnet-pwa), which serves
the endpoint this app reads.

## What changed, and why

Upstream stores each provider's OAuth access **and refresh** tokens on the device, which you extract
by hand from CLI configs and paste into Settings. That has three problems: it only supports the three
providers someone hand-wrote integrations for; the refresh path is fragile (upstream's README opens
with a known-issue notice for Claude refresh failing); and your provider credentials live on a phone.

This fork reads CodexBar's `dashboard-v1` snapshot instead. The host already talks to every provider
and returns one already-authenticated, identity-redacted document.

| | Upstream | This fork |
| --- | --- | --- |
| Providers | 3 (Claude, Codex, Gemini) | Whatever your host enables (CodexBar supports 60+) |
| Setup | Paste 2–4 tokens per provider | Paste one URL |
| Token refresh | On-device, per provider | None — the host owns it |
| Credentials on phone | Yes, encrypted | None, in the recommended setup |
| Adding a provider | Write a Kotlin integration | Enable it in CodexBar |

Removed: `core/network/{claude,codex,gemini}` and `core/security` — the per-provider API clients, the
token-refresh services, and the encrypted credential store — plus `TokenRefreshWorker`, which existed
only to keep those tokens alive.

Kept, because they're the reason to have a native app at all: the Glance **home-screen widget**, the
**Quick Settings tile**, **WorkManager** background refresh, and threshold **notifications**.

## Architecture

```
┌──────────────── phone ────────────────┐         ┌─────── your machine ───────┐
│  Dashboard ─┐                         │         │                            │
│  Widget ────┼─▶ SnapshotRepository ───┼─https──▶│ tailnet proxy ─▶ codexbar  │
│  Tile ──────┤      └─ cached()        │ tailnet │  (holds token)     serve   │
│  Worker ────┘                         │         │                            │
└───────────────────────────────────────┘         └────────────────────────────┘
```

One repository, one endpoint — the fan-out across providers happens on the host.

The widget, tile, and a cold launch all render from `SnapshotRepository.cached()`, so they paint
instantly and never make the launcher wait on the network. `QuotaRefreshWorker` owns refreshing, and
repaints the widget afterwards.

## Setup

1. Stand up the backend — see
   [codexbar-tailnet-pwa](https://github.com/simonsteiner/codexbar-tailnet-pwa).
2. Install the app, open **Settings**, and enter the server URL *including the port*:
   `https://your-host.your-tailnet.ts.net:8443`
3. Tap **Test connection** — it reports how many providers came back.

Leave the token field empty. The proxy injects the bearer token host-side, so nothing secret is
stored on the phone. Set a token only if you point the app straight at `codexbar serve`, in which
case it calls `/dashboard/v1/snapshot` directly instead of `/api/snapshot`.

## Reserve first

Every surface leads with what's **left**, not what's spent — "35% left · 65% used" — because the
question this app exists to answer is "can I start that long task". `remainingPercent` comes from the
payload rather than being derived, since the host rounds the two figures independently.

## Building

```bash
export ANDROID_HOME=~/Android/sdk
./gradlew assembleDebug
```

Needs a JDK with `javac` (a headless JRE is not enough) and `platforms;android-35`.

### Installing on a phone over the tailnet

No USB or `adb` needed: serve the debug APK from a loopback port, put it on the tailnet with
`tailscale serve`, and download it in the phone's browser.

```bash
mkdir -p ~/.cache/codexbar-apk
ln -sf "$PWD/app/build/outputs/apk/debug/app-debug.apk" ~/.cache/codexbar-apk/codexbar.apk
(cd ~/.cache/codexbar-apk && python3 -m http.server <loopback port> --bind 127.0.0.1) &
tailscale serve --bg --https=<port> <loopback port>
```

Then open `https://your-host.your-tailnet.ts.net:<port>/codexbar.apk` on the phone and install it.

- The python hop is there because `tailscale serve` needs root to serve a file path, but not to
  proxy a loopback port.
- Pick a `<port>` no other mapping uses: `tailscale serve` replaces an existing one without asking.
- The symlink means a rebuild is served as soon as it lands.
- The `tailscale serve` mapping persists, but `http.server` dies with your shell session. Restart
  it before the next download; the mapping needs no change. `tailscale serve --https=<port> off`
  removes it.
- There's no logcat this way: a crash on launch only shows up on the phone itself.

## Status

The data layer, DI, dashboard, settings, widget, tile, worker, and notifications are all rewritten
and the debug APK builds. **Not yet run on a physical device** — treat device behaviour, and the
widget layout in particular, as unverified.

Known limitation: background refresh depends on the tailnet being reachable when WorkManager fires.
If the phone is dozing with the tunnel idle, or the host is asleep, the refresh fails and retries
with backoff — the widget keeps showing the last cached values until it succeeds.

## License

MIT, inherited from upstream. Builds on [CodexBar](https://github.com/steipete/CodexBar) by Peter
Steinberger and [CodexBar-android](https://github.com/hyunnnchoi/CodexBar-android) by hyunnnchoi,
both MIT.

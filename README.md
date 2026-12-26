# RigPulse

RigPulse is an Android hardware telemetry and system-specs dashboard (Jetpack Compose / Material 3) for monitoring on-device metrics and remote Windows, macOS, and Linux computers over LAN or Tailscale/VPN.

## Supported Backends

| Backend | Default Port | Endpoint(s) | Notes |
| --- | --- | --- | --- |
| **RigPulse Agent** | `8765` | `/stats`, `/health` | Lightweight Python 3 + `psutil` companion script (`rigpulse_agent.py`), with optional NVIDIA GPU stats via `nvidia-smi`. |
| **LibreHardwareMonitor** / OpenHardwareMonitor | `8085` | `/data.json` | Windows remote web server (*Options → Remote Web Server → Run*). |
| **Glances** | `61208` | `/api/4/all`, `/api/3/all` | Cross-platform REST API (`glances -w`). |
| **Netdata** | `19999` | `/api/v1/info`, `/api/v1/data` | Linux/macOS real-time telemetry server. |
| **Auto-Detect** | `8765` | Port-ordered probe | Automatically probes supported backends; hosts that resolve as `RigPulse Agent` are pinned so subsequent failed polls do not trigger fallback probes. |

## Running `rigpulse_agent.py`

The standalone [`rigpulse_agent.py`](rigpulse_agent.py) script matches the companion script bundled inside the Android app. It refreshes telemetry once per second in a background thread and serves cached JSON on `http://0.0.0.0:8765/stats` (plus `GET`/`HEAD` on `/health`).

### Windows (PowerShell)

```powershell
python -m venv .venv
.\.venv\Scripts\pip install psutil
.\.venv\Scripts\python rigpulse_agent.py
```

If connecting from another device on the LAN, allow inbound TCP port `8765` in Windows Defender Firewall (elevated PowerShell):

```powershell
New-NetFirewallRule -DisplayName "RigPulse Agent" -Direction Inbound -Protocol TCP -LocalPort 8765 -Action Allow
```

### macOS

```bash
python3 -m venv .venv
.venv/bin/pip install psutil
.venv/bin/python rigpulse_agent.py
```

### Linux

```bash
python3 -m venv .venv
.venv/bin/pip install psutil
.venv/bin/python rigpulse_agent.py
```

### Verify & Connect

1. Check the agent locally or from another host:
   - `http://<host-ip>:8765/health` → `{"ok":true}`
   - `http://<host-ip>:8765/stats` → JSON hardware snapshot
2. In the RigPulse Android app, open **Computers → Add Computer**, enter the host's LAN or Tailscale IP with port `8765` (protocol **RigPulse Agent** or **Auto-Detect**), and tap **Save**.

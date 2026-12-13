# Siobi Monitor

Aplikasi Android pemantau server pribadi lewat jaringan Tailscale.

- **SSH polling**: metrik hanya-baca (load, RAM, disk, uptime) tiap 60 detik.
- **Realtime (opsional)**: agent Go kecil di server push metrik tiap 5 detik
  ke backend Go; aplikasi menerima lewat WebSocket. Heartbeat terlewat =
  OFFLINE. Notifikasi Android saat server/service bermasalah, grafik
  riwayat CPU/RAM, dan dashboard web dari backend yang sama.
- Daftar server ditambah sendiri di Pengaturan dan tersimpan hanya di HP.
  Kunci SSH dibuat di HP; kunci privat tidak pernah keluar perangkat.
- Pembaruan dalam aplikasi dari GitHub Release `terbaru`.

## Struktur

- `app/` — aplikasi Android (Kotlin, Jetpack Compose Material 3).
- `server/cmd/backend` — backend realtime (Go, pustaka standar saja).
- `server/cmd/agent` — agent pemantau (Go, pustaka standar saja).

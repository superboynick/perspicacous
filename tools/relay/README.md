# Breakline 双机竞速

两名玩家各用一台电脑，在同一条赛道上各跑各的。中继只处理房间、倒计时、位置、通过的最高门号和成绩。玩家互不碰撞。跑墙、磁轨、风口和落地都在本机计算。单人模式无需中继。

## 怎么玩

1. 两台电脑打开同一版 [CUTLINE](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip)，标题按 **N**。
2. 已配置的房主用方向键选赛道，按回车建房，按 **C** 复制整条邀请。私下发给对手。
3. 对手按 **Ctrl+V** 粘贴，按回车加入。同一中继配置下也可直接输入八位码。按退格清除邀请。
4. 两人按回车准备，倒计时结束后同时起跑。按住 **W** 可提前准备。青色人影是对手，右上角显示延迟。
5. 中间门都可以跳过。穿过终点门就能完成比赛。**E** 回到实际通过的最高编号门，**R** 重回起点，计时继续。**Esc** 离开房间。结算后双方按回车重赛。

房间使用单独的计时规则和内存成绩。离开房间不会覆盖单人纪录或录像。掉线后服务端保留座位 12 秒。起跑前掉线需要重新准备，起跑后比赛继续计时。单场上限 10 分钟，房间最多保留两小时。

## Run a private relay

The desktop client runs on Java 17 or newer. The server is a separate Go process. The public game download contains no server address or owner credentials.

For a local test, run the following from this directory on a machine with Go 1.24 or newer.

```sh
go test ./...
go build -o relay .
./relay -dir certs -init 127.0.0.1:34403
./relay -dir certs -listen 127.0.0.1:34403
```

Copy `certs/cutline-relay.txt` to the host player's home directory as `.cutline-relay`. On Windows the destination is `%USERPROFILE%\.cutline-relay`. Close the lobby and press **N** again to reload it. For tests you can supply `-Dcutline.relay=path/to/profile` to Java.

The profile lets the owner create rooms. Keep it private. Give the guest the invitation from **C**. Invitations contain the possible relay addresses, certificate fingerprint and room code. Use a trusted conversation and only join people you know.

### Linux NAS with Docker

Build for the NAS CPU, using `amd64` for x86-64 or `arm64` for ARM64. The Docker build uses only the compiled executable. For cross-compilation, copy the executable, Dockerfile, .dockerignore and compose.yaml to a dedicated NAS folder before running the Docker commands.

```sh
CGO_ENABLED=0 GOOS=linux GOARCH=amd64 go build -trimpath -ldflags="-s -w" -o relay .
docker build --network none -t cutline-relay:local .
mkdir -m 700 certs
printf 'CUTLINE_USER=%s:%s\n' "$(id -u)" "$(id -g)" > .env
docker run --rm --network none --cap-drop ALL --security-opt no-new-privileges \
  --user "$(id -u):$(id -g)" -v "$PWD/certs:/certs" cutline-relay:local \
  -init relay.example.org:34403 192.0.2.10:34403
docker compose up -d --no-build
curl --cacert certs/relay.crt https://127.0.0.1:34403/health
```

Replace the example endpoints with addresses that reach your relay. You can supply one to five addresses, including bracketed IPv6 addresses. Run as the non-root owner of the directory. The game uses one TLS WebSocket endpoint at `/cutline/v1` on TCP 34403. A guest outside your home network needs a working route to that port. For a public IPv4 address at a router, forward the dedicated game port to that NAS port only for the time you need it. Keep all management services private.

For a short public playtest, set `CUTLINE_PUBLIC_UNTIL` in the Compose `.env` file to an RFC 3339 deadline in UTC. A directly connected public client is disconnected at that time. LAN addresses and private mesh addresses are exempt. A gateway that replaces the incoming source with a private address can hide the original source, so give the router's mapping its own expiry.

Provisioning creates a self-signed relay certificate with the given names and addresses, a host permission and a private key. Clients verify the fingerprint from the invitation and the endpoint name. If an address changes or the certificate expires, provision a fresh directory, replace the host profile and share new invitations. Never commit the contents of `certs`. Stop only this service with `docker compose down`.

### What the relay verifies

Two independent sessions receive a shared start timestamp. Timing uses monotonic clocks. Reconnects carry a separate seat credential. The server validates course identifiers, round numbers, frame sizes, numeric bounds and the final gate report. It compares the locally timed finish splits. This is a friendly race system. A modified client could misreport a result. No public rankings are updated.

The server keeps room data in memory. It exposes no player directory or administration API. The use of Gorilla WebSocket is covered by [its license](GORILLA-LICENSE.txt).

## Local two-player check

本机测试用两个模拟玩家跑完每条赛道，检查邀请、倒计时、终点、重连和重赛。客机故意晚出发 375 毫秒，两端必须给出相同的完赛用时和名次。测试另加双向延迟，并让三个客机在途中断线。所有连接都走本机回环地址，测试使用临时凭据和模拟剪贴板。

Run from the repository root with JDK 17 or 21, Go 1.24 or newer and Python 3.10 or newer. The six races run in parallel. Each guest waits 375 ms before moving. The check expects that exact finish gap on both screens even with network delays. The disposable relay listens only on loopback and uses a temporary profile.

Windows PowerShell

```powershell
.\gradlew.bat testClasses installDist
go -C tools/relay test ./...
go -C tools/relay build -o ../../build/relay-check.exe .
py -3 tools/qa/check_online.py build/relay-check.exe
```

Linux or macOS

```sh
./gradlew testClasses installDist
go -C tools/relay test ./...
go -C tools/relay build -o ../../build/relay-check .
python3 tools/qa/check_online.py build/relay-check
```

The guest link delays each direction by 80–140 ms. It closes three connections after 9.8 seconds and checks that the guests regain their seats. Add `--direct` to the last command to run without these delays and disconnects. No test needs a real invitation, NAS or public port.

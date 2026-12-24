# Breakline 双机竞速

两名玩家各用一台电脑，在同一条赛道上各跑各的。中继只处理房间、倒计时、位置、通过的最高门号和成绩。玩家互不碰撞。跑墙、磁轨、风口和落地都在本机计算。单人模式无需中继。

**锁魂井 1v1 单挑走同一个中继。** 标题按 **N**，房主用方向键切到最后一项 **THE WELL · 1v1** 建房，其余步骤与断层竞速相同。每人 100 血、开局一把手枪，先拿 6 次击杀获胜；被击倒 2 秒后在自己出生点复活。位置、命中与血量由双方客户端判定并互发，中继只统计击杀数（`K`）并转发对局的 `E` 帧；这是好友赛，改过的客户端可以谎报，不计入任何排行。旧版中继不认 course 6，玩单挑需要部署新版 `tools/relay`。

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

Provisioning creates a self-signed relay certificate with the given names and addresses, a host permission and a private key. Clients verify the fingerprint from the invitation and the endpoint name. If an address changes or the certificate expires, provision a fresh directory, replace the host profile and share new invitations. Never commit the contents of `certs`. Stop only this service with `docker compose down`.

### What the relay verifies

Two independent sessions receive a shared start timestamp. Timing uses monotonic clocks. Reconnects carry a separate seat credential. The server validates course identifiers, round numbers, frame sizes, numeric bounds and the final gate report. It compares the locally timed finish splits. This is a friendly race system. A modified client could misreport a result. No public rankings are updated.

The server keeps room data in memory. It exposes no player directory or administration API. The use of Gorilla WebSocket is covered by [its license](GORILLA-LICENSE.txt).

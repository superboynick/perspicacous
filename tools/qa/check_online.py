"""Run the six Breakline matches with a disposable local TLS relay. Python 3.10+."""
import argparse
import asyncio
import os
from pathlib import Path
import random
import socket
import subprocess
import tempfile

LOOPBACK = "127.0.0.1"
ROOT = Path(__file__).resolve().parents[2]
HIDDEN = getattr(subprocess, "CREATE_NO_WINDOW", 0)


async def pump(reader, writer, seed):
    """Delay each stream in order without serializing the wait for every packet."""
    loop = asyncio.get_running_loop()
    rng = random.Random(seed)
    queue = asyncio.Queue(maxsize=64)

    async def read():
        while True:
            try:
                data = await reader.read(8192)
            except ConnectionError:
                data = b""
            await queue.put((loop.time() + rng.uniform(.080, .140), data))
            if not data:
                return

    feed = asyncio.create_task(read())
    try:
        while True:
            at, data = await queue.get()
            if not data:
                return
            await asyncio.sleep(max(0, at - loop.time()))
            writer.write(data)
            await writer.drain()
    finally:
        feed.cancel()
        await asyncio.gather(feed, return_exceptions=True)


class GuestLink:
    """Only guests pass through this socket. All six guests connect before the drops."""

    def __init__(self, port):
        self.port = port
        self.connections = 0
        self.drops = 0

    async def connect(self, reader, writer):
        self.connections += 1
        serial = self.connections
        tasks = []
        writers = [writer]
        try:
            other, back = await asyncio.open_connection(LOOPBACK, self.port)
            writers.append(back)
            tasks.extend((asyncio.create_task(pump(reader, back, serial * 2)),
                          asyncio.create_task(pump(other, writer, serial * 2 + 1))))
            if serial in (1, 3, 5):
                # After GO and before even the shortest recorded finish.
                tasks.append(asyncio.create_task(asyncio.sleep(9.8)))
            done, _ = await asyncio.wait(tasks, return_when=asyncio.FIRST_COMPLETED)
            if len(tasks) == 3 and tasks[-1] in done:
                self.drops += 1
        finally:
            for peer in writers:
                peer.close()
            for task in tasks:
                task.cancel()
            await asyncio.gather(*tasks, return_exceptions=True)
            await asyncio.gather(*(peer.wait_closed() for peer in writers), return_exceptions=True)


async def matches(cp, folder, port, drops):
    cmd = ["java", "-Xmx256m", f"-Dcutline.check.rejoins={drops}", "-cp", cp,
           "bell.OnlineChecks", str(folder / "cutline-relay.txt"), str(port)]
    client = await asyncio.create_subprocess_exec(
        *cmd, cwd=folder, creationflags=HIDDEN,
        stdout=asyncio.subprocess.PIPE, stderr=asyncio.subprocess.STDOUT)
    try:
        out, _ = await asyncio.wait_for(client.communicate(), timeout=100)
        print(out.decode(errors="replace"), end="")
        if client.returncode:
            raise SystemExit(client.returncode)
        if b"All six invitations, finishes and rematches passed." not in out:
            raise SystemExit("The six-track check did not finish.")
    finally:
        if client.returncode is None:
            client.kill()
            await client.wait()


async def run(relay, direct):
    lib = ROOT / "build/install/cutline/lib"
    tests = ROOT / "build/classes/java/test"
    if not lib.is_dir() or not (tests / "bell/OnlineChecks.class").is_file():
        raise SystemExit("Build the application and test classes with Gradle first.")
    cp = os.pathsep.join([str(tests), str(lib / "*")])
    with tempfile.TemporaryDirectory(prefix="breakline-") as tmp:
        folder = Path(tmp)
        with socket.socket() as probe:
            probe.bind((LOOPBACK, 0))
            port = probe.getsockname()[1]
        addr = f"{LOOPBACK}:{port}"
        cmd = [str(relay.resolve(strict=True)), "-dir", tmp]
        subprocess.run([*cmd, "-init", addr], cwd=tmp, check=True, timeout=10, creationflags=HIDDEN)
        with subprocess.Popen([*cmd, "-listen", addr], cwd=tmp, creationflags=HIDDEN) as server:
            try:
                for _ in range(50):
                    if server.poll() is not None:
                        raise SystemExit("Disposable relay stopped before the test.")
                    try:
                        with socket.create_connection((LOOPBACK, port), timeout=.2):
                            break
                    except OSError:
                        await asyncio.sleep(.05)
                else:
                    raise SystemExit("The loopback relay did not start.")
                if direct:
                    await matches(cp, folder, port, 0)
                    return
                link = GuestLink(port)
                proxy = await asyncio.start_server(link.connect, LOOPBACK, 0)
                async with proxy:
                    await matches(cp, folder, proxy.sockets[0].getsockname()[1], 3)
                if link.drops != 3 or link.connections < 9:
                    raise SystemExit(f"Only {link.drops} drops, {link.connections} guest connections.")
                print("Verified three interrupted guest streams and the replacement connections.")
            finally:
                if server.poll() is None:
                    server.terminate()
                    try:
                        server.wait(timeout=3)
                    except subprocess.TimeoutExpired:
                        server.kill()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("relay", type=Path, help="Path to the locally built CUTLINE relay executable")
    parser.add_argument("--direct", action="store_true", help="Skip guest delays and disconnections")
    args = parser.parse_args()
    asyncio.run(run(args.relay, args.direct))

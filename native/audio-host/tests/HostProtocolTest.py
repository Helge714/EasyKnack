"""Exercise the unchanged loopback protocol without audio hardware."""
import queue
import socket
import subprocess
import sys
import threading
import time
import uuid
import tempfile
import wave
from pathlib import Path


def check_decoder(executable):
    with tempfile.TemporaryDirectory() as directory:
        source = Path(directory) / "import-ä.wav"
        output = Path(directory) / "decoded-ä.pcm"
        with wave.open(str(source), "wb") as audio:
            audio.setparams((1, 2, 48000, 0, "NONE", "not compressed"))
            audio.writeframes(b"\x00\x10" * 32)
        result = subprocess.run([executable, "--decode-audio", str(source).encode("utf-8").hex(),
                                 str(output).encode("utf-8").hex()], capture_output=True, timeout=15)
        assert result.returncode == 0, result.stderr.decode(errors="replace")
        data = output.read_bytes()
        assert data[:8] == b"EKPCM001" and len(data) == 24 + 32 * 4


def check_host(executable):
    token = uuid.uuid4().hex
    process = subprocess.Popen([executable, token, "--null"], stdout=subprocess.PIPE,
                               stderr=subprocess.PIPE, text=True)
    lines = queue.Queue()
    errors = []
    def read_stdout():
        for line in process.stdout:
            lines.put(line.strip())
    def read_stderr():
        for line in process.stderr:
            if len(errors) < 100:
                errors.append(line)
    threading.Thread(target=read_stdout, daemon=True).start()
    threading.Thread(target=read_stderr, daemon=True).start()
    try:
        ready = lines.get(timeout=20).split()
        assert ready[:2] == ["READY", "15"], ready
        with socket.create_connection(("127.0.0.1", int(ready[2])), timeout=5) as connection:
            stream = connection.makefile("rwb", buffering=0)
            def command(text):
                stream.write((text + "\n").encode())
                answer = stream.readline().decode().strip()
                assert answer.startswith("OK"), (text, answer)
                return answer
            assert command("HELLO 15 " + token) == "OK 15"
            command("GRAPH 2 value value 0.25 @ c - out out 0 0 @ a a")
            command("ENDPOINTS")
            command("MIDI_INPUTS")
            command("PLAY")
            command("DRIVER_TRIGGER value:trigger")
            assert command("DRIVER_VALUES 1 value 0 0.6") == "OK"
            assert command("DRIVER_VALUES_AT 0 1000000000 1 value 0 0.7") == "OK"
            before = int(command("PING").split()[1])
            command("MIDI_KEYBOARD 1 6569104")
            time.sleep(0.1)
            assert int(command("PING").split()[1]) > before
            command("DIAGNOSTICS")
            command("STOP")
            command("QUIT")
            stream.close()
        assert process.wait(timeout=10) == 0, errors
    finally:
        if process.poll() is None:
            process.kill()
            process.wait(timeout=5)
        process.stdout.close()
        process.stderr.close()


if __name__ == "__main__":
    check_decoder(sys.argv[1])
    check_host(sys.argv[1])
    print("Host protocol tests passed")

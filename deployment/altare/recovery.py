#!/usr/bin/env python3
"""One bounded recovery attempt for the isolated native Altare sandbox."""

import argparse
import datetime
import fcntl
import hashlib
import json
import os
import re
from pathlib import Path
import socket
import subprocess
import sys
import time
from urllib.parse import urlsplit


class RecoveryError(Exception):
    pass


def log(message):
    print(f"{datetime.datetime.now(datetime.timezone.utc).isoformat()} {message}", flush=True)


def read_config(home):
    # This is an existing, owner-controlled shell environment file. Never print its values.
    result = subprocess.run(
        ["bash", "-c", 'set -e; set -a; source "$1"; env -0', "recovery", str(home / ".env")],
        capture_output=True, timeout=10, check=False,
    )
    if result.returncode:
        raise RecoveryError("configuration could not be loaded")
    return dict(entry.split("=", 1) for entry in result.stdout.decode().split("\0") if "=" in entry)


def process_name(arg0):
    return os.path.basename(os.fsdecode(arg0).split(" ", 1)[0])


def processes(kind, jar=None):
    found = []
    for path in Path("/proc").glob("[0-9]*/cmdline"):
        try:
            parts = path.read_bytes().split(b"\0")
        except (OSError, ProcessLookupError):
            continue
        if not parts or not parts[0]:
            continue
        executable = process_name(parts[0])
        if kind == "redis" and executable in ("redis-server",):
            found.append(int(path.parent.name))
        if kind == "java" and executable == "java" and os.fsencode(str(jar)) in parts:
            found.append(int(path.parent.name))
    return found


def redis_processes():
    return processes("redis")


def java_processes(home):
    return processes("java", home / "app.jar")


def check_database(config, expected_database="acciora_bench"):
    if not re.fullmatch(r"[A-Za-z0-9_]+", expected_database or ""):
        raise RecoveryError("invalid expected database name")
    required = ("DATABASE_URL", "DATABASE_USERNAME", "DATABASE_PASSWORD", "REDIS_NAMESPACE")
    if any(not config.get(key) for key in required):
        raise RecoveryError("required database or namespace configuration is missing")
    url = config["DATABASE_URL"].removeprefix("jdbc:")
    parsed = urlsplit(url)
    if parsed.scheme not in ("postgresql", "postgres") or parsed.path != "/" + expected_database:
        raise RecoveryError("database does not match the expected database")
    if parsed.username or parsed.password:
        raise RecoveryError("database URL must not embed credentials")
    expected_host = os.environ.get("RECOVERY_EXPECTED_DB_HOST")
    expected_namespace = os.environ.get("RECOVERY_EXPECTED_REDIS_NAMESPACE")
    if not expected_host or not expected_namespace:
        raise RecoveryError("expected database host and Redis namespace must be explicitly supplied")
    if parsed.hostname != expected_host or config["REDIS_NAMESPACE"] != expected_namespace:
        raise RecoveryError("database host or Redis namespace does not match the expected isolated target")
    env = {**os.environ, "PGUSER": config["DATABASE_USERNAME"],
           "PGPASSWORD": config["DATABASE_PASSWORD"], "PGCONNECT_TIMEOUT": "10"}
    try:
        result = subprocess.run(["psql", "-X", "-A", "-t", "-v", "ON_ERROR_STOP=1",
                                 url, "-c", "SELECT current_database()"],
                                env=env, capture_output=True, timeout=15, check=False)
    except (OSError, subprocess.TimeoutExpired) as error:
        raise RecoveryError("PostgreSQL connectivity check failed") from error
    if result.returncode or result.stdout.decode().strip() != expected_database:
        raise RecoveryError("PostgreSQL connectivity or database identity check failed")


def redis_ready(home):
    env = {**os.environ, "REDISCLI_AUTH": (home / "redis.pass").read_text().strip()}
    try:
        result = subprocess.run(["redis-cli", "-h", "127.0.0.1", "-p", "6379", "PING"],
                                capture_output=True, env=env, timeout=3, check=False)
        return result.returncode == 0 and result.stdout.strip() == b"PONG"
    except (OSError, subprocess.TimeoutExpired):
        return False


def start_redis(home):
    password = (home / "redis.pass").read_text().strip()
    if not password:
        raise RecoveryError("Redis password file is empty")
    command = ["redis-server", "-", "--bind", "127.0.0.1", "--protected-mode", "yes",
               "--port", "6379", "--dir", str(home / "redis-data"),
               "--dbfilename", "dump.rdb", "--appendonly", "yes", "--appendfsync", "everysec",
               "--save", "3600", "1", "--maxmemory", "256mb", "--maxmemory-policy", "noeviction",
               "--logfile", str(home / "redis.log"), "--daemonize", "yes"]
    try:
        result = subprocess.run(command, input=f"requirepass {json.dumps(password)}\n".encode(),
                                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                                timeout=15, check=False)
    except (OSError, subprocess.TimeoutExpired) as error:
        raise RecoveryError("Redis startup command failed or timed out") from error
    if result.returncode:
        raise RecoveryError(f"Redis startup command exited {result.returncode}; inspect redis.log")


def local_ready(config):
    return http_ready(f"http://127.0.0.1:{config.get('BACKEND_PORT', '8080')}/actuator/health/readiness")


def public_ready(base):
    return http_ready(f"{base.rstrip('/')}/actuator/health/readiness")


def http_ready(url):
    try:
        return subprocess.run(["curl", "-fsS", "--max-time", "3", "-o", "/dev/null", url],
                              stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                              timeout=5, check=False).returncode == 0
    except (OSError, subprocess.TimeoutExpired):
        return False


def start_java(home, config):
    password = (home / "redis.pass").read_text().strip()
    env = {**config, "REDIS_URL": f"redis://:{password}@127.0.0.1:6379",
           "JAVA_TOOL_OPTIONS": "-XX:MaxRAMPercentage=55"}
    with (home / "app.log").open("ab") as output:
        try:
            return subprocess.Popen(["/opt/jre25/bin/java", "-jar", str(home / "app.jar"),
                                     f"--server.port={config.get('BACKEND_PORT', '8080')}"],
                                    cwd=home, env=env, stdin=subprocess.DEVNULL,
                                    stdout=output, stderr=subprocess.STDOUT, start_new_session=True)
        except OSError as error:
            raise RecoveryError("Java startup command failed") from error


def wait_until(check, timeout):
    deadline = time.monotonic() + timeout
    while True:
        if check():
            return True
        if time.monotonic() >= deadline:
            return False
        time.sleep(min(2, max(0, deadline - time.monotonic())))


def port_in_use(port):
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as probe:
        probe.settimeout(1)
        return probe.connect_ex(("127.0.0.1", port)) == 0


def recover(home, public_url, timeout=180, expected_database="acciora_bench"):
    for name in (".env", "redis.pass", "app.jar", "redis-data"):
        if not (home / name).exists():
            raise RecoveryError(f"required path missing: {name}")
    if not (home / "redis-data").is_dir():
        raise RecoveryError("Redis data path is not a directory")
    for name in (".env", "redis.pass"):
        if (home / name).stat().st_mode & 0o077:
            raise RecoveryError(f"unsafe permissions on {name}")
    expected_sha = os.environ.get("RECOVERY_EXPECTED_JAR_SHA256", "")
    if len(expected_sha) != 64:
        raise RecoveryError("expected JAR SHA-256 must be explicitly supplied")
    with (home / "app.jar").open("rb") as jar:
        digest = hashlib.file_digest(jar, "sha256").hexdigest()
    if digest != expected_sha.lower():
        raise RecoveryError("JAR SHA-256 does not match the expected artifact")
    with (home / "recovery.lock").open("a") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError as error:
            raise RecoveryError("another recovery attempt holds the lock") from error
        config = read_config(home)
        check_database(config, expected_database)
        log("PostgreSQL identity and connectivity verified")
        redis_pids = redis_processes()
        if len(redis_pids) > 1:
            raise RecoveryError("multiple Redis processes detected")
        if not redis_pids:
            if port_in_use(6379):
                raise RecoveryError("Redis port is occupied by an unrecognized process")
            start_redis(home)
        if not wait_until(lambda: redis_ready(home), min(timeout, 30)):
            raise RecoveryError("Redis not ready; Java was not started")
        log("Redis ready")
        java_pids = java_processes(home)
        if len(java_pids) > 1:
            raise RecoveryError("multiple application processes detected")
        if not java_pids:
            try:
                port = int(config.get("BACKEND_PORT", "8080"))
            except ValueError as error:
                raise RecoveryError("invalid backend port") from error
            if not 1 <= port <= 65535 or port_in_use(port):
                raise RecoveryError("backend port is invalid or occupied by an unrecognized process")
            start_java(home, config)
        if not wait_until(lambda: local_ready(config), timeout):
            raise RecoveryError("application not ready; inspect app.log; process was not restarted")
        log("local readiness verified")
        if not wait_until(lambda: public_ready(public_url), min(timeout, 30)):
            raise RecoveryError("public readiness unavailable; application left running")
        log("public readiness verified")
        return True


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--home", type=Path, default=Path("/opt/acciora"))
    parser.add_argument("--public-url", required=True)
    parser.add_argument("--timeout", type=int, default=180)
    parser.add_argument("--expected-database", default="acciora_bench")
    args = parser.parse_args()
    if args.timeout < 1 or args.timeout > 600 or not args.public_url.startswith("https://"):
        parser.error("timeout must be 1-600 seconds and public URL must use HTTPS")
    if not re.fullmatch(r"[A-Za-z0-9_]+", args.expected_database):
        parser.error("expected database must be a valid database name")
    try:
        recover(args.home, args.public_url, args.timeout, args.expected_database)
    except (RecoveryError, OSError, UnicodeError) as error:
        log(f"recovery failed: {error}")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

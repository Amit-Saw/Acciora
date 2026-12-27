import fcntl
import hashlib
import importlib.util
import pathlib
import tempfile
import unittest
from unittest.mock import patch

SPEC = importlib.util.spec_from_file_location("recovery", pathlib.Path(__file__).with_name("recovery.py"))
recovery = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(recovery)
REAL_CHECK_DATABASE = recovery.check_database


class ConfigTest(unittest.TestCase):
    def test_invalid_shell_configuration_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            home = pathlib.Path(directory)
            (home / ".env").write_text("not a valid shell command\n", encoding="utf-8")
            with self.assertRaises(recovery.RecoveryError):
                recovery.read_config(home)


class RecoveryTest(unittest.TestCase):
    def test_sandbox_process_name_with_redis_title(self):
        self.assertEqual(recovery.process_name(b"redis-server 127.0.0.1:6379"), "redis-server")
        self.assertEqual(recovery.process_name(b"/opt/jre25/bin/java"), "java")

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.home = pathlib.Path(self.temp.name)
        for name in (".env", "redis.pass", "app.jar"):
            (self.home / name).write_text("test", encoding="utf-8")
        for name in (".env", "redis.pass"):
            (self.home / name).chmod(0o600)
        (self.home / "redis-data").mkdir()
        self.config = {"DATABASE_URL": "jdbc:postgresql://test/acciora_bench",
                       "DATABASE_USERNAME": "test", "DATABASE_PASSWORD": "test",
                       "REDIS_NAMESPACE": "acciora:test", "BACKEND_PORT": "28683"}
        env = patch.dict("os.environ", {"RECOVERY_EXPECTED_JAR_SHA256": hashlib.sha256(b"test").hexdigest()})
        env.start()
        self.addCleanup(env.stop)
        self.mocks = [
            patch.object(recovery, "read_config", return_value=self.config),
            patch.object(recovery, "check_database"),
            patch.object(recovery, "redis_processes", return_value=[]),
            patch.object(recovery, "java_processes", return_value=[]),
            patch.object(recovery, "redis_ready", return_value=True),
            patch.object(recovery, "start_redis"),
            patch.object(recovery, "local_ready", return_value=True),
            patch.object(recovery, "public_ready", return_value=True),
            patch.object(recovery, "start_java"),
            patch.object(recovery, "port_in_use", return_value=False),
        ]
        self.mocked = {p.attribute: p.start() for p in self.mocks}
        for p in self.mocks:
            self.addCleanup(p.stop)

    def run_recovery(self, **kwargs):
        return recovery.recover(self.home, "https://api.example.test", timeout=0, **kwargs)

    def test_expected_database_is_passed_to_database_check(self):
        self.assertTrue(self.run_recovery(expected_database="acciora_submission"))
        self.mocked["check_database"].assert_called_once_with(
            self.config, "acciora_submission")

    def test_database_name_must_match_the_expected_one(self):
        config = {**self.config,
                  "DATABASE_URL": "jdbc:postgresql://db.example.test/acciora_submission"}
        env = patch.dict("os.environ", {"RECOVERY_EXPECTED_DB_HOST": "db.example.test",
                                        "RECOVERY_EXPECTED_REDIS_NAMESPACE": "acciora:test"})
        env.start()
        self.addCleanup(env.stop)
        with patch.object(recovery.subprocess, "run") as run:
            with self.assertRaises(recovery.RecoveryError):
                REAL_CHECK_DATABASE(config, "acciora_bench")
            run.assert_not_called()
            run.return_value.returncode = 0
            run.return_value.stdout = b"acciora_submission\n"
            REAL_CHECK_DATABASE(config, "acciora_submission")
            run.assert_called_once()

    def test_missing_configuration_fails_before_dependencies(self):
        (self.home / ".env").unlink()
        with self.assertRaises(recovery.RecoveryError):
            self.run_recovery()
        self.mocked["start_redis"].assert_not_called()
        self.mocked["start_java"].assert_not_called()

    def test_lock_contention_fails_without_starting_processes(self):
        with (self.home / "recovery.lock").open("w") as lock:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
            with self.assertRaises(recovery.RecoveryError):
                self.run_recovery()
        self.mocked["start_java"].assert_not_called()

    def test_redis_failure_never_starts_java(self):
        self.mocked["redis_ready"].return_value = False
        with self.assertRaises(recovery.RecoveryError):
            self.run_recovery()
        self.mocked["start_java"].assert_not_called()

    def test_database_failure_never_starts_processes(self):
        self.mocked["check_database"].side_effect = recovery.RecoveryError("database")
        with self.assertRaises(recovery.RecoveryError):
            self.run_recovery()
        self.mocked["start_redis"].assert_not_called()
        self.mocked["start_java"].assert_not_called()

    def test_existing_healthy_processes_are_not_restarted(self):
        self.mocked["redis_processes"].return_value = [10]
        self.mocked["java_processes"].return_value = [20]
        self.assertTrue(self.run_recovery())
        self.assertTrue(self.run_recovery())
        self.mocked["start_redis"].assert_not_called()
        self.mocked["start_java"].assert_not_called()

    def test_unhealthy_existing_java_is_not_duplicated(self):
        self.mocked["redis_processes"].return_value = [10]
        self.mocked["java_processes"].return_value = [20]
        self.mocked["local_ready"].return_value = False
        with self.assertRaises(recovery.RecoveryError):
            self.run_recovery()
        self.mocked["start_java"].assert_not_called()

    def test_duplicate_java_processes_are_rejected(self):
        self.mocked["redis_processes"].return_value = [10]
        self.mocked["java_processes"].return_value = [20, 21]
        with self.assertRaises(recovery.RecoveryError):
            self.run_recovery()
        self.mocked["start_java"].assert_not_called()

    def test_unrecognized_redis_port_is_not_replaced(self):
        self.mocked["port_in_use"].return_value = True
        with self.assertRaises(recovery.RecoveryError):
            self.run_recovery()
        self.mocked["start_redis"].assert_not_called()
        self.mocked["start_java"].assert_not_called()

    def test_wrong_artifact_hash_is_rejected(self):
        (self.home / "app.jar").write_text("unexpected", encoding="utf-8")
        with self.assertRaises(recovery.RecoveryError):
            self.run_recovery()
        self.mocked["check_database"].assert_not_called()

    def test_startup_timeout_is_failure(self):
        self.mocked["local_ready"].return_value = False
        with self.assertRaises(recovery.RecoveryError):
            self.run_recovery()


if __name__ == "__main__":
    unittest.main()

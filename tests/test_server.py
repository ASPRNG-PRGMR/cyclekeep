"""Check fixture boundaries and that the prototype cannot expose repository files."""

from datetime import date
from http.client import HTTPConnection
from http.server import ThreadingHTTPServer
import json
import threading
import unittest

from cyclekeep.demo import demo_data
from cyclekeep.server import PrototypeHandler


class DemoTests(unittest.TestCase):
    def test_seed_is_synthetic_unique_and_in_the_past(self):
        for today in (date(2026, 12, 1), date(2028, 3, 1), date(2027, 1, 2)):
            with self.subTest(today=today):
                seed = demo_data(today)
                self.assertTrue(seed["demo"])
                self.assertEqual(len(seed["records"]), 14)
                dates = [record["date"] for record in seed["records"]]
                self.assertEqual(len(dates), len(set(dates)))
                self.assertTrue(all(date.fromisoformat(value) < today for value in dates))

    def test_seed_calls_do_not_share_mutable_records(self):
        first = demo_data()
        first["records"][0]["note"] = "edited"
        self.assertNotEqual(demo_data()["records"][0]["note"], "edited")


class ServerTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server = ThreadingHTTPServer(("127.0.0.1", 0), PrototypeHandler)
        cls.thread = threading.Thread(target=cls.server.serve_forever, daemon=True)
        cls.thread.start()

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()
        cls.thread.join()

    def request(self, method, path, headers=None):
        connection = HTTPConnection("127.0.0.1", self.server.server_port)
        try:
            connection.request(method, path, headers=headers or {})
            response = connection.getresponse()
            return response.status, dict(response.getheaders()), response.read()
        finally:
            connection.close()

    def test_page_and_demo_are_read_only_and_not_cached(self):
        status, headers, body = self.request("GET", "/")
        self.assertEqual(status, 200)
        self.assertIn(b"Cyclekeep", body)
        self.assertEqual(headers["Cache-Control"], "no-store")
        self.assertIn("frame-ancestors 'none'", headers["Content-Security-Policy"])
        status, _, body = self.request("GET", "/api/demo")
        self.assertEqual(status, 200)
        self.assertTrue(json.loads(body)["demo"])
        self.assertEqual(self.request("POST", "/api/demo")[0], 501)

    def test_repository_and_path_traversal_are_not_served(self):
        for path in ("/README.md", "/plan.md", "/.git/config", "/venv/pyvenv.cfg",
                     "/static/../plan.md", "/static/%2e%2e/plan.md", "/static/"):
            with self.subTest(path=path):
                self.assertEqual(self.request("GET", path)[0], 404)

    def test_foreign_host_is_rejected(self):
        self.assertEqual(self.request("GET", "/api/demo", {"Host": "untrusted.example"})[0], 403)

    def test_head_returns_headers_without_body(self):
        status, headers, body = self.request("HEAD", "/static/app.js")
        self.assertEqual(status, 200)
        self.assertGreater(int(headers["Content-Length"]), 0)
        self.assertEqual(body, b"")


if __name__ == "__main__":
    unittest.main()

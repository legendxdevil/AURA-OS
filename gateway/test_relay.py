import http.client
import json
import threading
import unittest
from relay import make_server, route

class RelayTest(unittest.TestCase):
    def test_wire(self):
        calls = []
        def post(*args):
            calls.append(args)
            return {"output":[{"type":"message","content":[{"type":"output_text","text":"time"}]}],
                    "content":[{"type":"tool_use"},{"type":"text","text":"camera kholo"}]}
        env = dict(OPENAI_API_KEY="a",ANTHROPIC_API_KEY="b",OPENAI_MODEL="one",ANTHROPIC_MODEL="two")
        self.assertEqual(route("openai","why",env,post),"time")
        self.assertEqual(route("anthropic","how",env,post),"camera kholo")
        self.assertEqual(calls[0][:2],("api.openai.com","/v1/responses"))
        self.assertEqual(calls[1][:2],("api.anthropic.com","/v1/messages"))
        self.assertFalse(calls[0][3]["store"])
        self.assertNotIn("Authorization",calls[1][2])
        self.assertNotIn("x-api-key",calls[0][2])
        with self.assertRaises(ValueError):
            route("unknown","why",env,post)
        self.assertEqual(len(calls),2)

    def test_local_http(self):
        token = "a"*40
        calls = []
        def ask(p,q):
            calls.append((p,q))
            if q=="error":
                raise RuntimeError("private data")
            return "open camera"
        with make_server(token,ask,0) as app:
            thread = threading.Thread(target=app.serve_forever,daemon=True)
            thread.start()
            try:
                def query(status,key=token,**extra):
                    client = http.client.HTTPConnection(*app.server_address,timeout=3)
                    body = json.dumps(dict({"provider":"openai","prompt":"hi"},**extra))
                    client.request("POST","/v1/ask",body,{"Authorization":"Bearer "+key,"Content-Type":"application/json"})
                    result = client.getresponse()
                    data = result.read()
                    client.close()
                    self.assertEqual(result.status,status)
                    self.assertNotIn(b"private data",data)
                    return json.loads(data)
                query(401,key="wrong")
                query(400,provider="other")
                query(400,history=["private"])
                query(400,prompt="x"*257)
                self.assertEqual(calls,[])
                query(502,prompt="error")
                for i in range(4):
                    self.assertEqual(query(200),{"answer":"open camera"})
                query(429)
                self.assertEqual(len(calls),5)
            finally:
                app.shutdown()
                thread.join()

if __name__ == "__main__":
    unittest.main()

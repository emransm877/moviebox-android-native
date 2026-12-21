import importlib.util
from pathlib import Path
import tempfile
import unittest
spec=importlib.util.spec_from_file_location("sync_legal_assets",Path(__file__).with_name("sync_legal_assets.py"));module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
class NewlineTests(unittest.TestCase):
 def test_crlf_authoring_files_produce_checkout_stable_lf_assets(self):
  with tempfile.TemporaryDirectory() as directory:
   root=Path(directory);(root/"docs").mkdir();(root/"LICENSE").write_bytes(b"MIT License\r\nCopyright Owner\r\n");(root/"THIRD_PARTY_NOTICES.md").write_bytes(b"Notices\r\n");(root/"docs/PRIVACY.md").write_bytes(b"Privacy\r\n");cache=root/"cache";pom=cache/"org.example"/"owned-fixture"/"1.0"/"hash";pom.mkdir(parents=True);(pom/"fixture.pom").write_text('<project><licenses><license><name>Apache License 2.0</name><url>https://www.apache.org/licenses/LICENSE-2.0</url></license></licenses></project>',encoding="utf-8");model=root/"model.xml";model.write_text('<dependencies><package><dependency name="org.example:owned-fixture:1.0@jar"/></package></dependencies>',encoding="utf-8");previous=module.ROOT
   try:
    module.ROOT=root;files,count=module.expected_files(model,cache);self.assertEqual(1,count);self.assertEqual("MIT License\nCopyright Owner\n",files["PROJECT-MIT.txt"]);self.assertEqual("Privacy\n",files["PRIVACY.txt"]);self.assertNotIn("\r",files["THIRD-PARTY-NOTICES.txt"])
   finally:module.ROOT=previous
if __name__=="__main__":unittest.main()

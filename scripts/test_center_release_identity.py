import copy
import unittest
from center_release_identity import *
class CenterReleaseIdentityTest(unittest.TestCase):
    def test_candidate(self):
        src="a"*40
        x=dict(packageName=PACKAGE,versionName="1.1.2",versionCode=10102,certificateSha256=CERT,sourceSha=src,runId="123")
        self.assertEqual(identity(x,src,"123"),("1.1.2",10102))
        for patch in (dict(versionName="1.1.2-debug"),dict(versionCode=0),dict(certificateSha256="b"*64),dict(sourceSha="b"*40),dict(runId="456"),dict(packageName="other")):
            y=copy.deepcopy(x);y.update(patch)
            with self.assertRaises(ValueError):identity(y,src,"123")
    def test_release(self):
        x=dict(tag_name="v1.1.1",draft=False,prerelease=False,assets=[dict(name="phantom-center.apk",digest="sha256:"+"a"*64,size=100)])
        self.assertEqual(release_identity(x),("v1.1.1","a"*64,100))
        for size in (1,1_999_999_999,2_000_000_000):
            self.assertEqual(release_identity(dict(x,assets=[dict(x["assets"][0],size=size)]))[2],size)
        with self.assertRaises(ValueError): release_identity(dict(x,assets=[dict(x["assets"][0],size=2_000_000_001)]))
        for patch in (dict(tag_name="v1.1.1-beta"),dict(prerelease=True),dict(draft=True),dict(assets=[]),dict(assets=x["assets"]*2)):
            y=copy.deepcopy(x);y.update(patch)
            with self.assertRaises(ValueError):release_identity(y)
    def test_upgrade(self):
        self.assertEqual(badging("package: name='com.apkhub.app' versionCode='10101' versionName='1.1.1'"),("1.1.1",10101))
        require_upgrade(("1.1.9",100),("1.1.10",101))
        for before,after in ((("1.1.2",10102),("1.1.2",10102)),(("1.1.2",10102),("1.1.1",10103)),(("1.1.1",10103),("1.1.2",10102))):
            with self.assertRaises(ValueError):require_upgrade(before,after)
if __name__=="__main__": unittest.main()

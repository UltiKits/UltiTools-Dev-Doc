import pathlib
import subprocess
import tempfile
import unittest


CHECKER = pathlib.Path(__file__).with_name('check-rendered-anchors.py')


class RenderedAnchorsTest(unittest.TestCase):
    def check(self, files):
        with tempfile.TemporaryDirectory() as temp:
            root = pathlib.Path(temp)
            for name, content in files.items():
                target = root / name
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_text(content, encoding='utf-8')
            return subprocess.run(['python3', CHECKER, root], capture_output=True, text=True)

    def test_javadoc_requires_browser_navigation(self):
        result = self.check({'index.html': '<a href="/api/">Javadoc</a>'})
        self.assertEqual(result.returncode, 1)
        self.assertIn('Javadoc needs a target', result.stderr)

    def test_local_links_use_rendered_ids_and_redirects(self):
        result = self.check({
            'guide/start.html': '''<a href='#current'>Current</a><h2 id=current>Current</h2>
                <a href='next.html?lang=zh#%E7%AB%A0'>Next</a>
                <a href='https://dev.ultikits.com/zh/v7.0.0/#legacy'>Home</a>
                <a href='/retired/next#%E7%AB%A0'>Redirect</a>
                <a href='https://elsewhere.test/guide/next#missing'>External</a>
                <a target='_self' href='/api/com/Plugin.html#method()'>Javadoc proxy</a>
                <!-- <a href='#not-a-link'>Comment</a> -->''',
            'guide/next.html': '<h2 id="章">Chapter</h2>',
            'zh/v7.0.0.html': '<a name="legacy"></a>',
            '_redirects': '/retired/* /guide/:splat 301\n',
        })
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn('4 anchor links', result.stdout)

    def test_missing_fragments_and_pages_fail_with_source_and_href(self):
        result = self.check({
            'index.html': '<a href="#gone"></a>\n<a href="/unbuilt#section"></a>',
        })
        self.assertEqual(result.returncode, 1)
        self.assertIn('index.html:1: #gone', result.stderr)
        self.assertIn('index.html:2: /unbuilt#section', result.stderr)

    def test_empty_dist_fails(self):
        result = self.check({})
        self.assertEqual(result.returncode, 1)
        self.assertIn('no rendered HTML', result.stderr)


if __name__ == '__main__':
    unittest.main()

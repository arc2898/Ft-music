"""Check FT-music website metadata and exported store-package consistency without network access."""
import json
import re
import subprocess
import sys
import tempfile
from html.parser import HTMLParser
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
BASE = 'https://arc2898.github.io/Ft-music/'


class Page(HTMLParser):
    def __init__(self, text):
        super().__init__()
        self.tags = []
        self.in_title = False
        self.title = []
        self.feed(text)

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        self.tags.append((tag, attrs))
        if tag == 'title':
            self.in_title = True

    def handle_endtag(self, tag):
        if tag == 'title':
            self.in_title = False

    def handle_data(self, text):
        if self.in_title:
            self.title.append(text)

    def matches(self, tag, **attrs):
        return [a for t, a in self.tags if t == tag and all(a.get(k) == v for k, v in attrs.items())]


home = Page((ROOT / 'site/index.html').read_text())
assert len(home.matches('h1')) == 1
assert len(home.matches('link', rel='canonical', href=BASE)) == 1
assert len(home.matches('meta', name='description')) == 1
assert 100 <= len(home.matches('meta', name='description')[0]['content']) <= 170
assert 'FT-music' in ''.join(home.title)
assert home.matches('meta', property='og:site_name', content='FT-music')
assert home.matches('meta', name='twitter:title') and home.matches('meta', name='twitter:description')
assert home.matches('meta', property='og:image')[0]['content'] == BASE + 'img/share-card-v3.jpg'
for tag, attrs in home.tags:
    if tag == 'img':
        assert 'alt' in attrs

privacy = Page((ROOT / 'site/privacy/index.html').read_text())
assert len(privacy.matches('h1')) == 1
urls = [node.text for node in ElementTree.parse(ROOT / 'site/sitemap.xml').iter('{http://www.sitemaps.org/schemas/sitemap/0.9}loc')]
assert BASE in urls
assert all(url.startswith(BASE) for url in urls)
assert not any('/usage' in url or '/together' in url for url in urls)

with tempfile.TemporaryDirectory() as directory:
    subprocess.run([sys.executable, str(ROOT / 'scripts/prepare-store-package.py'), '--commit', 'a' * 40, '--output', directory], check=True)
    output = Path(directory)
    manifest = json.loads((output / 'release.json').read_text())
    gradle = (ROOT / 'app/build.gradle.kts').read_text()
    assert manifest['versionName'] == re.search(r'versionName = "([^"]+)"', gradle)[1]
    assert manifest['versionCode'] == int(re.search(r'versionCode = (\d+)', gradle)[1])
    assert manifest['packageName'] == 'com.opentune'
    recipe = (output / 'fdroid/com.opentune.yml').read_text()
    assert '@COMMIT@' not in recipe and '@VERSION@' not in recipe and '@VERSION_CODE@' not in recipe
    assert 'a' * 40 in recipe and 'unsignedRelease=true' in recipe and 'universalOnly=true' in recipe
    assert (output / 'PUBLISHING.md').is_file()

print('FT-music website metadata and store-package checks passed; release metadata matches Gradle and no private routes are indexed.')

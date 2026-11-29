(() => {
  const apkLink = document.getElementById('apk-link');
  const releaseLink = document.getElementById('release-link');
  const status = document.getElementById('release-status');

  async function updateReleaseLinks() {
    let url = 'https://api.github.com/repos/adamveld12/saff/releases?per_page=100';
    let latest = null;

    while (url) {
      const response = await fetch(url, { headers: { Accept: 'application/vnd.github+json' } });
      if (!response.ok) throw new Error('Could not load releases');
      const releases = await response.json();

      for (const release of releases) {
        const match = /^v\d{4}\.\d{2}\.\d{2}-(\d+)\.(\d+)$/.exec(release.tag_name);
        if (release.draft || !match) continue;
        const asset = release.assets.find((item) =>
          item.name === `saff-${release.tag_name}.apk` && item.state === 'uploaded'
        );
        if (!asset) continue;
        const run = Number(match[1]);
        const attempt = Number(match[2]);
        if (!latest || run > latest.run || (run === latest.run && attempt > latest.attempt)) {
          latest = { release, asset, run, attempt };
        }
      }

      const next = response.headers.get('Link')?.match(/<([^>]+)>;\s*rel="next"/);
      url = next ? next[1] : null;
    }

    if (!latest) throw new Error('No trunk release with an APK');
    apkLink.href = latest.asset.browser_download_url;
    apkLink.textContent = 'Download APK';
    releaseLink.href = latest.release.html_url;
    releaseLink.textContent = 'Release notes';
    status.textContent = `${latest.release.tag_name}${latest.release.prerelease ? ' (prerelease)' : ''}`;
  }

  status.textContent = 'Looking up the latest trunk release…';
  updateReleaseLinks().catch(() => {
    status.textContent = 'Could not load the latest release. Browse releases on GitHub instead.';
  });
})();

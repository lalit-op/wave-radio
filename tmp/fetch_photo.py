import urllib.request
import re
import os

url = 'https://photos.app.goo.gl/UEBByudQ1q6VkJSp8'
req = urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)'})
with urllib.request.urlopen(req) as resp:
    content = resp.read().decode('utf-8', errors='ignore')
    final_url = resp.geturl()
    print('Final URL:', final_url)

    # find all https://lh3.googleusercontent.com links
    lh3_links = set(re.findall(r'https://lh3\.googleusercontent\.com/[a-zA-Z0-9_\-]+', content))
    print('Found lh3 links:', len(lh3_links))
    for link in list(lh3_links)[:10]:
        print(link)

    # find og:image
    og = re.findall(r'property="og:image"\s+content="([^"]+)"', content)
    if not og:
        og = re.findall(r'content="([^"]+)"\s+property="og:image"', content)
    print('og:', og)

    best_url = None
    if og:
        best_url = og[0]
    elif lh3_links:
        # Pick the one that is likely the photo
        best_url = list(lh3_links)[0]

    if best_url:
        print('Downloading from:', best_url)
        # Download image
        img_req = urllib.request.Request(best_url, headers={'User-Agent': 'Mozilla/5.0'})
        with urllib.request.urlopen(img_req) as img_resp:
            img_data = img_resp.read()
            with open('/tmp/downloaded_logo.png', 'wb') as f:
                f.write(img_data)
            print('Saved /tmp/downloaded_logo.png, size:', len(img_data))

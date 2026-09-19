import json

with open("app/src/main/assets/stations.json", "r", encoding="utf-8") as f:
    stations = json.load(f)

stations_by_id = {s["id"]: s for s in stations}

# Verified live active streams
verified_updates = {
    1: {
        "name": "Vividh Bharati (विविध भारती)",
        "slogan": "देश की सुरीली धड़कन • National Service",
        "category": "AIR",
        "location": "New Delhi, India",
        "url": "https://air.pc.cdn.bitgravity.com/air/live/pbaudio001/playlist.m3u8",
        "logo": "https://onlineradiofm.in/assets/image/radio/180/vividh_bharati.webp",
        "image": "https://onlineradiofm.in/assets/image/radio/180/vividh_bharati.webp",
        "isTrending": True,
        "isPopular": True,
        "frequency": "AIR 102.8",
        "description": "Vividh Bharati is the premier radio channel of All India Radio broadcasting Bollywood classics, news, and entertainment."
    },
    2: {
        "name": "All India Radio Live",
        "slogan": "बहुजन हिताय बहुजन सुखाय",
        "category": "AIR",
        "location": "National, India",
        "url": "https://airhlspush.pc.cdn.bitgravity.com/httppush/hlspbaudio002/hlspbaudio00264kbps.m3u8",
        "logo": "https://c.ndtvimg.com/2019-01/190mnkj8_all-india-radio-air_625x300_04_January_19.jpg",
        "image": "https://c.ndtvimg.com/2019-01/190mnkj8_all-india-radio-air_625x300_04_January_19.jpg",
        "isTrending": True,
        "isPopular": True,
        "frequency": "AIR National",
        "description": "The national public radio broadcaster of India, delivering comprehensive news, arts, and cultural programs nationwide."
    },
    3: {
        "name": "AIR FM Gold",
        "slogan": "106.4 FM • Golden Era Melodies & Live News",
        "category": "AIR",
        "location": "Delhi / Mumbai",
        "url": "https://airhlspush.pc.cdn.bitgravity.com/httppush/hlspbaudio005/hlspbaudio00564kbps.m3u8",
        "logo": "https://onlineradiofm.in/assets/image/radio/180/fmgold.webp",
        "image": "https://onlineradiofm.in/assets/image/radio/180/fmgold.webp",
        "isTrending": True,
        "isPopular": True,
        "frequency": "106.4 FM",
        "description": "AIR FM Gold brings you the timeless classics of Hindi cinema alongside hourly news bulletins."
    },
    4: {
        "name": "AIR FM Rainbow",
        "slogan": "दिल से दिल तक • 102.6 FM",
        "category": "AIR",
        "location": "Metro Stations",
        "url": "https://airhlspush.pc.cdn.bitgravity.com/httppush/hlspbaudio004/hlspbaudio00464kbps.m3u8",
        "logo": "https://onlineradiofm.in/assets/image/radio/180/fm-rainbow.jpg",
        "image": "https://onlineradiofm.in/assets/image/radio/180/fm-rainbow.jpg",
        "isTrending": True,
        "isPopular": True,
        "frequency": "102.6 FM",
        "description": "Vibrant youth channel featuring contemporary music, RJ chat, and upbeat infotainment."
    },
    5: {
        "name": "AIR Indraprastha",
        "slogan": "Delhi Culture & Heritage Channel",
        "category": "AIR",
        "location": "Delhi, India",
        "url": "https://airhlspush.pc.cdn.bitgravity.com/httppush/hlspbaudio006/hlspbaudio00664kbps.m3u8",
        "logo": "https://onlineradiofm.in/assets/image/radio/180/indrapastha.jpg",
        "image": "https://onlineradiofm.in/assets/image/radio/180/indrapastha.jpg",
        "isTrending": True,
        "isPopular": True,
        "frequency": "MW 819 kHz",
        "description": "Special broadcast of All India Radio serving the Capital region with cultural and community programs."
    },
    6: {
        "name": "Radio Mirchi Dubai",
        "slogan": "102.4 FM • It is Hot! Bollywood Hits",
        "category": "Bollywood",
        "location": "Dubai / UAE",
        "url": "https://playerservices.streamtheworld.com/api/livestream-redirect/DUB_HIN_GSTAAC.m3u8",
        "logo": "https://onlineradiofm.in/assets/image/radio/180/mirchi-dubai.png",
        "image": "https://onlineradiofm.in/assets/image/radio/180/mirchi-dubai.png",
        "isTrending": True,
        "isPopular": True,
        "frequency": "102.4 FM",
        "description": "The hottest Bollywood and Desi music station broadcasting live to listeners across the globe."
    },
    7: {
        "name": "Radio Mirchi New Jersey",
        "slogan": "92.7 FM • Mirchi Sunne Wale Always Khush",
        "category": "Bollywood",
        "location": "USA / Global",
        "url": "https://playerservices.streamtheworld.com/api/livestream-redirect/NJS_HIN_ESTAAC.m3u8",
        "logo": "https://onlineradiofm.in/assets/image/radio/180/jersey.png",
        "image": "https://onlineradiofm.in/assets/image/radio/180/jersey.png",
        "isTrending": True,
        "isPopular": True,
        "frequency": "92.7 FM",
        "description": "International Hindi radio featuring nonstop upbeat chartbusters and celebrity interviews."
    },
    8: {
        "name": "Bollywood 2010s",
        "slogan": "Golden Hits of 2010 Decade",
        "category": "Bollywood",
        "location": "Mumbai, India",
        "url": "https://drive.uber.radio/uber/bollywood2010s/icecast.audio",
        "logo": "https://onlineradiofm.in/assets/image/radio/180/bollywood2010.jpg",
        "image": "https://onlineradiofm.in/assets/image/radio/180/bollywood2010.jpg",
        "isTrending": True,
        "isPopular": True,
        "frequency": "Digital 320k",
        "description": "Continuous uninterrupted streaming of blockbuster Bollywood hits from 2010 to 2019."
    },
    9: {
        "name": "Mirchi Top 20",
        "slogan": "Top 20 Trending Chartbusters",
        "category": "Bollywood",
        "location": "Mumbai, India",
        "url": "https://drive.uber.radio/uber/bollywoodnow/icecast.audio",
        "logo": "https://onlineradiofm.in/assets/image/radio/180/mirchitop20.jpg",
        "image": "https://onlineradiofm.in/assets/image/radio/180/mirchitop20.jpg",
        "isTrending": True,
        "isPopular": True,
        "frequency": "Digital HD",
        "description": "Official weekly countdown of the most played songs across all major streaming services."
    },
    10: {
        "name": "Bollywood Love",
        "slogan": "Romantic Melodies & Acoustic Love",
        "category": "Bollywood",
        "location": "India",
        "url": "https://drive.uber.radio/uber/bollywoodlove/icecast.audio",
        "logo": "https://onlineradiofm.in/assets/image/radio/180/bollywoodlove.jpg",
        "image": "https://onlineradiofm.in/assets/image/radio/180/bollywoodlove.jpg",
        "isTrending": True,
        "isPopular": True,
        "frequency": "Digital HQ",
        "description": "Mellow acoustic melodies, romantic duets, and heartfelt tracks for every mood."
    }
}

for sid, data in verified_updates.items():
    if sid in stations_by_id:
        stations_by_id[sid].update(data)

with open("app/src/main/assets/stations.json", "w", encoding="utf-8") as f:
    json.dump(stations, f, indent=2, ensure_ascii=False)

print("Updated top stations successfully!")

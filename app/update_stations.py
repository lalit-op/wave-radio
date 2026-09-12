import json

json_data = [
 {
   "category": "Hindi FM Radios",
   "name": "Mirchi 1024",
   "url": "http://51.255.235.165:5476/;stream.mp3",
   "image": "http://tamilfmradios.com/images/mirchi1024.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Mirchi",
   "url": "https://listen.openstream.co/4603/audio",
   "image": "http://tamilfmradios.com/images/radiomirchi.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Mirchi Fiji",
   "url": "https://peridot.streamguys1.com:7150/MirchiFiji",
   "image": "http://tamilfmradios.com/images/mirchifmfiji.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Delhi FM Rainbow",
   "url": "http://airhlspush.pc.cdn.bitgravity.com/httppush/hlspbaudio004/hlspbaudio004_Auto.m3u8",
   "image": "http://tamilfmradios.com/images/fmrainbowdelhi1.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Mirchi Dubai",
   "url": "https://playerservices.streamtheworld.com/api/livestream-redirect/DUB_HIN_GSTAAC.m3u8",
   "image": "http://tamilfmradios.com/images/radiomirchi.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Mirchi Bahrain",
   "url": "https://listen.openstream.co/5711/audio",
   "image": "http://tamilfmradios.com/images/radiomirchi.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Mirchi QATAR",
   "url": "https://playerservices.streamtheworld.com/api/livestream-redirect/QAT_HIN_GSTAAC.m3u8",
   "image": "http://tamilfmradios.com/images/radiomirchi.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Big FM",
   "url": "https://funasia.streamguys1.com/live4",
   "image": "http://tamilfmradios.com/images/bigfm12.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Kadak FM",
   "url": "https://admn-radio-cdn-lb.starzplayarabia.com/out/v1/admn_radio_enc/kadak/kadak_hls_nd/index_kadakfm_audio_enc_ara.m3u8",
   "image": "http://tamilfmradios.com/images/kadakfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Suno 87.7 FM",
   "url": "https://playerservices.streamtheworld.com/api/livestream-redirect/SP_R4994213_SC",
   "image": "http://tamilfmradios.com/images/suno877fm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Mirchi USA",
   "url": "https://playerservices.streamtheworld.com/api/livestream-redirect/NJS_HIN_ESTAAC.m3u8",
   "image": "http://tamilfmradios.com/images/radiomirchi.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Rangrez",
   "url": "https://das-edge16-live365-dal02.cdnstream.com/a37825",
   "image": "http://tamilfmradios.com/images/radiorangrez.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Desi Chai Radio",
   "url": "https://uksoutha.streaming.broadcast.radio/desichairadio",
   "image": "https://tamilfmradios.com/images/desichairadio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Masti Singapore",
   "url": "https://streamasiahlscdn.atc-labs.com/radiosgmasti.m3u8",
   "image": "https://tamilfmradios.com/images/radiomastisg.jpg"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio spice AU",
   "url": "https://stream.lava.net.au/au_wa_878fm_radiospice",
   "image": "http://tamilfmradios.com/images/radiospiceau.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Vividh Bharati FM",
   "url": "http://air.pc.cdn.bitgravity.com/air/live/pbaudio001/playlist.m3u8",
   "image": "http://tamilfmradios.com/images/vividhbharathi.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "FM Gold",
   "url": "http://airhlspush.pc.cdn.bitgravity.com/httppush/hlspbaudio005/hlspbaudio005_Auto.m3u8",
   "image": "http://tamilfmradios.com/images/fmgold.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio City Hindi",
   "url": "http://69.162.124.24:8888/Hindi",
   "image": "http://tamilfmradios.com/images/radiocity.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Oho Radio Bharat",
   "url": "http://mehramedia.com:9308/stream",
   "image": "http://tamilfmradios.com/images/ohoradiobharat.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Fun Asia 104.9",
   "url": "https://funasia.streamguys1.com/noads-live-1",
   "image": "http://tamilfmradios.com/images/funasiaradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Olive 106.3",
   "url": "http://playerservices.streamtheworld.com/api/livestream-redirect/OLIVE1063.mp3",
   "image": "http://tamilfmradios.com/images/radioolive.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Humm FM 106.2 NZ",
   "url": "https://mediaworks.streamguys1.com/humm_net/playlist.m3u8",
   "image": "http://tamilfmradios.com/images/hummfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "East FM",
   "url": "https://eastfm-atunwadigital.streamguys1.com/eastfm",
   "image": "http://tamilfmradios.com/images/eastfmkenya.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Bolly 92.3 FM",
   "url": "http://www.streamcontrol.net:12010/;",
   "image": "http://tamilfmradios.com/images/bolly923fm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Mohabbat Radio",
   "url": "http://sp14.instainternet.com:8272/stream",
   "image": "http://tamilfmradios.com/images/mohabbatradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Intense 102.9",
   "url": "http://ice6.securenetsystems.net/INTRADIO?type=.mp3",
   "image": "http://tamilfmradios.com/images/intense1029.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Link FM",
   "url": "https://cast4.asurahosting.com/proxy/linkfmp1/stream",
   "image": "http://tamilfmradios.com/images/linkfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Awaz FM 107.2",
   "url": "http://uksoutha.streaming.broadcast.radio/awazfm",
   "image": "http://tamilfmradios.com/images/awaz107.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Lucknow FM Rainbow",
   "url": "http://air.pc.cdn.bitgravity.com/air/live/pbaudio046/playlist.m3u8",
   "image": "http://tamilfmradios.com/images/fmrainbowlucknow.jpg"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Ujala Radio",
   "url": "http://stream.ujala.nl/ujala",
   "image": "http://tamilfmradios.com/images/ugalaradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Bhopal FM",
   "url": "http://air.pc.cdn.bitgravity.com/air/live/pbaudio146/playlist.m3u8",
   "image": "http://tamilfmradios.com/images/bhopal.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Nyra Raleigh",
   "url": "https://streams.radio.co/s8d06d0298/listen",
   "image": "http://tamilfmradios.com/images/radio-nyra.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Patna FM",
   "url": "http://air.pc.cdn.bitgravity.com/air/live/pbaudio252/playlist.m3u8",
   "image": "http://tamilfmradios.com/images/airpatna.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Live FM 107.2 BH",
   "url": "https://stream.aiir.com/dbv0rxpwp6ytv",
   "image": "http://tamilfmradios.com/images/livefm1072.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Techno Friends FM",
   "url": "https://a1.asurahosting.com/listen/techno_with_friends_/radio.mp3",
   "image": "http://tamilfmradios.com/images/technofm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Zindagi 1170 AM",
   "url": "https://us9.maindigitalstream.com/ssl/RadioZindagi",
   "image": "http://tamilfmradios.com/images/rz1170.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "360 Radio",
   "url": "http://listen.radioking.com/radio/493456/stream/550438",
   "image": "http://tamilfmradios.com/images/360radionew.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Dehotties",
   "url": "https://s6.myradiostream.com/:15054/;",
   "image": "http://tamilfmradios.com/images/radiodehotties.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Box FM",
   "url": "https://streamasiahlscdn.atc-labs.com/boxfm.m3u8",
   "image": "http://tamilfmradios.com/images/boxfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Jaipur FM",
   "url": "http://air.pc.cdn.bitgravity.com/air/live/pbaudio192/playlist.m3u8",
   "image": "http://tamilfmradios.com/images/airjaipur.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "EBC Radio WWTR 1170 AM",
   "url": "http://ice7.securenetsystems.net/WWTR",
   "image": "http://tamilfmradios.com/images/ebcradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Shimla FM",
   "url": "http://air.pc.cdn.bitgravity.com/air/live/pbaudio042/playlist.m3u8",
   "image": "http://tamilfmradios.com/images/RADIO_336736.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Masala Radio",
   "url": "https://s3.voscast.com:10201/stream.mp3",
   "image": "http://tamilfmradios.com/images/masalaradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Oye India",
   "url": "http://janus.shoutca.st:8060/stream",
   "image": "http://tamilfmradios.com/images/oyeindianew.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Faza",
   "url": "http://209.97.134.54:8000/radiofaza",
   "image": "http://tamilfmradios.com/images/radiofaza.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Chaska Oman",
   "url": "https://qurum.ddns.net:8000/radio.mp3",
   "image": "http://tamilfmradios.com/images/radiochaska.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Sabras Radio",
   "url": "http://radio.canstream.co.uk:8025/live.mp3",
   "image": "http://tamilfmradios.com/images/sabrasradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Walk Talk Radio",
   "url": "http://streamasiacdn.atc-labs.com/walktalkradio.aac",
   "image": "http://tamilfmradios.com/images/walktalkradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Taal FM",
   "url": "https://radio.mbconline.xyz/hls/tallfm.m3u8",
   "image": "http://tamilfmradios.com/images/taalfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Lyca Radio London",
   "url": "http://ads-direct.sharp-stream.com/1458.mp3",
   "image": "http://tamilfmradios.com/images/lycaradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Lyca Radio Manchester",
   "url": "https://listen-lycaradio.sharp-stream.com/802_asian_sound_radio_192_mp3",
   "image": "http://tamilfmradios.com/images/lycaman.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Lyca Radio Leicester",
   "url": "https://listen-lycaradio.sharp-stream.com/831_lyca_radio_leicester_192_mp3",
   "image": "http://tamilfmradios.com/images/lycalei.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Spice 98.8 FM UK",
   "url": "http://spice988fm.radioca.st/stream",
   "image": "http://tamilfmradios.com/images/spicefmuk.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Vibe FM 105.4",
   "url": "http://ccfz.dyndns.org:4427/vfm",
   "image": "http://tamilfmradios.com/images/vibefm1058.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Apni Awaz",
   "url": "https://cupcake.citrus3.com:8274/stream",
   "image": "http://tamilfmradios.com/images/apniawaz.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Asian Star 101.6 FM",
   "url": "http://icecast.commedia.org.uk:8000/asianstar.mp3",
   "image": "http://tamilfmradios.com/images/asianstarfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "SLBC Asia Hindi",
   "url": "http://220.247.227.6:8000/Asiastream",
   "image": "http://tamilfmradios.com/images/slbcasia.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "CMR HD Hindi",
   "url": "https://live.cmr24.net/CMR/Desi_Music-MQ/icecast.audio",
   "image": "http://tamilfmradios.com/images/cmrhindihdradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Garam Masala",
   "url": "https://broadcast.shoutcheap.com/proxy/radiogar/stream",
   "image": "https://tamilfmradios.com/images/radiogarammasala1.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Vahon FM",
   "url": "http://onlineradio.websoftitnepal.com/8030/stream",
   "image": "http://tamilfmradios.com/images/vahonfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Zindagi Seattle",
   "url": "http://us9.streamingpulse.com:7520/stream",
   "image": "http://tamilfmradios.com/images/rzse.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Spice FM",
   "url": "https://listen.radioking.com/radio/708806/stream/774323",
   "image": "http://tamilfmradios.com/images/radiospicefm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Best FM",
   "url": "https://radio.mbconline.xyz/hls/bestfm.m3u8",
   "image": "http://tamilfmradios.com/images/bestfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Bollywood Muziq",
   "url": "https://stream.zeno.fm/uy91e749fv8uv",
   "image": "http://tamilfmradios.com/images/bollywoodmuziq.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Lyca 1458",
   "url": "https://listen-lycaradio.sharp-stream.com/1458.mp3",
   "image": "http://tamilfmradios.com/images/lyca1458.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Frequence India Radio",
   "url": "https://listen.radioking.com/radio/640183/stream/703171",
   "image": "http://tamilfmradios.com/images/frequenceindia.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Apna Radio NY",
   "url": "https://ec3.yesstreaming.net:1675/stream",
   "image": "http://tamilfmradios.com/images/apnaradiony.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Seattle Desi Radio",
   "url": "https://das-edge17-live365-dal02.cdnstream.com/a45587 ",
   "image": "http://tamilfmradios.com/images/seattledesiradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Rim Jhim Radio",
   "url": "http://134.209.0.236:8000/RIMJ2",
   "image": "http://tamilfmradios.com/images/rimjhimradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Fever FM 107.3",
   "url": "http://radio.canstream.co.uk:8115/live.mp3",
   "image": "http://tamilfmradios.com/images/asianfeverfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Asian Community FM",
   "url": "https://mystation.micast.media/radio/8090/radio.mp3",
   "image": "http://tamilfmradios.com/images/asiancommunityfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "BBC Asian Network",
   "url": "https://a.files.bbci.co.uk/ms6/live/3441A116-B12E-4D2F-ACA8-C1984642FA4B/audio/simulcast/hls/nonuk/audio_syndication_low_sbr_v1/cfs/bbc_asian_network.m3u8",
   "image": "http://tamilfmradios.com/images/bbcasiannetwork.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Humm FM 103.5",
   "url": "http://ice10.securenetsystems.net/HUMFM",
   "image": "http://tamilfmradios.com/images/humfm103.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Plus Indiz",
   "url": "http://streamer.radio.co/sed5c5a375/listen",
   "image": "http://tamilfmradios.com/images/radioplusindiz.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Tarana",
   "url": "http://peridot.streamguys.com:7150/TaranaVHQ.aac",
   "image": "http://tamilfmradios.com/images/radiotarana.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Tune India",
   "url": "http://s2.radio.co/se5e166e2f/listen",
   "image": "http://tamilfmradios.com/images/tuneindiaradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Biryani",
   "url": "https://worldradio.online/proxy/?q=http://streamer.radio.co/s54bfcfe74/listen",
   "image": "http://tamilfmradios.com/images/radiobiryani.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Bharat FM",
   "url": "http://s2.radio.co/s44bb88930/listen",
   "image": "http://tamilfmradios.com/images/bharatfmnew.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Sangeet Radio",
   "url": "https://ice8.securenetsystems.net/SGTRADIO",
   "image": "http://tamilfmradios.com/images/sangeetradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Brisvaani 1701 AM",
   "url": "http://217.182.133.224:8980/stream",
   "image": "http://tamilfmradios.com/images/brisvaani1.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Australian Hindi FM",
   "url": "https://samcloud.spacial.com/api/listen?sid=140393&m=sc&rid=297555&t=ssl",
   "image": "http://tamilfmradios.com/images/australianindianradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Indian Link Radio",
   "url": "https://indianlink1.radioca.st/;",
   "image": "http://tamilfmradios.com/images/indianlinkradio1.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Navtarang Australia",
   "url": "http://radionavtarang.serverroom.us:7308/;stream.mp3",
   "image": "http://tamilfmradios.com/images/radionavtarangaustralia.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Rangoli Radio",
   "url": "https://listen.radioking.com/radio/416320/stream/469264",
   "image": "http://tamilfmradios.com/images/rangoliradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Ek Sitara",
   "url": "http://eksitara-radiohosting2.radioca.st/stream",
   "image": "http://tamilfmradios.com/images/eksitararadio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Pehchaan",
   "url": "http://mscp3.live-streams.nl:8050/stream",
   "image": "http://tamilfmradios.com/images/radiopehchaannew.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Masti AU",
   "url": "http://162.244.80.118:9460/;stream.mp3",
   "image": "http://tamilfmradios.com/images/radiomasti.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Zindagi Toronto",
   "url": "http://us9.streamingpulse.com:7524/stream",
   "image": "http://tamilfmradios.com/images/rzto.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Zindagi 540 AM",
   "url": "http://us9.streamingpulse.com:7417/stream",
   "image": "http://tamilfmradios.com/images/rz540.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Zindagi Chicago",
   "url": "http://us9.streamingpulse.com:7349/stream",
   "image": "https://tamilfmradios.com/images/rzch.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Zindagi Houston",
   "url": "http://us9.streamingpulse.com:7522/stream",
   "image": "http://tamilfmradios.com/images/rzho.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Rasonic",
   "url": "http://108.59.9.147:8136/;",
   "image": "http://tamilfmradios.com/images/radiorasonic.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Asian Sound Radio",
   "url": "https://listen-nation.sharp-stream.com/802_asian_sound_radio_192_mp3",
   "image": "http://tamilfmradios.com/images/asiansoundradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Oye Radio",
   "url": "https://stream3.themediasite.co.uk:8070/stream",
   "image": "http://tamilfmradios.com/images/oyeradioau.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Caravan",
   "url": "https://streamlky.alsolnet.com/radiocaravanaudio",
   "image": "http://tamilfmradios.com/images/radiocaravan.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Intamixx Radio",
   "url": "https://intamixx.no-ip.com:8002/;",
   "image": "http://tamilfmradios.com/images/intamixxradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "CHIN 91.9 FM",
   "url": "http://ice24.securenetsystems.net/CHINFM1",
   "image": "http://tamilfmradios.com/images/chin919.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Asian Radio Live",
   "url": "https://cast6.asurahosting.com/proxy/asianrad/stream",
   "image": "http://tamilfmradios.com/images/asianradiolive.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Awaaz",
   "url": "http://mediaserv38.live-streams.nl:8039/stream",
   "image": "http://tamilfmradios.com/images/radioawaaznlnew.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Asian Music Radio",
   "url": "http://s7.citrus3.com:8288/stream",
   "image": "http://tamilfmradios.com/images/asianmusicradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Sunrise FM BRX01",
   "url": "http://stream.sunrisefm.nl:9600/stream",
   "image": "http://tamilfmradios.com/images/sunrisefm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Sunrise FM NL",
   "url": "http://stream.sfmstreaming.nl:8218/stream",
   "image": "http://tamilfmradios.com/images/sunrisefm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Hindvani",
   "url": "https://edge.iono.fm/xice/129_high.aac",
   "image": "http://tamilfmradios.com/images/hindvani.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "NUSound Radio 92 FM",
   "url": "https://radio.canstream.co.uk:8158/live.mp3",
   "image": "http://tamilfmradios.com/images/nusoundradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Dhoom USA 1150 AM",
   "url": "http://ca7.rcast.net:8018/;stream.mp3",
   "image": "http://tamilfmradios.com/images/radiodhoom.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Sargam",
   "url": "https://stream.rcs.revma.com/8a38ru8a303vv",
   "image": "http://tamilfmradios.com/images/radiosargam.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Apna",
   "url": "http://ca.rcast.net:8048/;",
   "image": "http://tamilfmradios.com/images/radioapna.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Sangam UK",
   "url": "http://streaming.radio.co/s58948a3f0/listen",
   "image": "http://tamilfmradios.com/images/radiosangamuk.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Sajawaat",
   "url": "https://usa3.fastcast4u.com/proxy/radiosajawat?mp=/1",
   "image": "http://tamilfmradios.com/images/radiosajawaat.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Sangam NL",
   "url": "http://mediaserv68.live-streams.nl:8067/stream",
   "image": "http://tamilfmradios.com/images/radiosangam.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Sitara FM",
   "url": "https://server6.radio-streams.net:18048/stream",
   "image": "http://tamilfmradios.com/images/sitarafm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "NTN Radio",
   "url": "http://auds1.intacs.com/ntnradio",
   "image": "http://tamilfmradios.com/images/ntnradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Ambur Radio",
   "url": "http://37.59.40.90:8388/;",
   "image": "http://tamilfmradios.com/images/amburradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Naya Andaz Radio",
   "url": "http://radionayaandaz.out.airtime.pro:8000/radionayaandaz_a",
   "image": "http://tamilfmradios.com/images/nayaandaz.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Aakashvani 106.5 FM",
   "url": "https://streams.radiomast.io/3ccc1156-fcf8-4ba7-9a0c-28e3a465e1ae",
   "image": "http://tamilfmradios.com/images/aakashvani.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Guyana HD",
   "url": "https://a6.asurahosting.com:7940/radio.mp3",
   "image": "http://tamilfmradios.com/images/radioguyana.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Guyana INC",
   "url": "https://stream.radio.co/s9668e2ab5/listen",
   "image": "http://tamilfmradios.com/images/radioguyanainc.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Lotus FM",
   "url": "https://playerservices.streamtheworld.com/api/livestream-redirect/LOTUSFMAAC.aac",
   "image": "http://tamilfmradios.com/images/lotusfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "92.2 Eastwave Radio",
   "url": "http://82.145.41.8:21271/;",
   "image": "http://tamilfmradios.com/images/922eastwave.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio 90.5 FM",
   "url": "https://ice42.securenetsystems.net/CR90?type=.mp3",
   "image": "http://tamilfmradios.com/images/radio90fm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Top FM Mauritius",
   "url": "https://s1.radioforge.com:4433/topfmlive/stream",
   "image": "http://tamilfmradios.com/images/topfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Eava FM",
   "url": "http://live.canstream.co.uk:8000/eavafm.mp3",
   "image": "http://tamilfmradios.com/images/eavafm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Sangeet FM Spain",
   "url": "https://streams.radiomast.io/22e2c991-fc0c-4242-8cba-0a64d0aea809",
   "image": "http://tamilfmradios.com/images/sangeetfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Azad US",
   "url": "https://usa2.fastcast4u.com/proxy/jgivvimk?mp=/1?ver=832529",
   "image": "http://tamilfmradios.com/images/radioazad.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Afsana",
   "url": "http://us9.streamingpulse.com:7058/stream",
   "image": "http://tamilfmradios.com/images/radioafsana1.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Shuddh desi Radio",
   "url": "https://streamer.radio.co/se30891e37/low",
   "image": "http://tamilfmradios.com/images/shuddhdesiradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Mastana",
   "url": "http://radiomastanaaustralia.serverroom.net:9170/;",
   "image": "http://tamilfmradios.com/images/radiomastana.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Aap ki Awaaz",
   "url": "https://streaming05.liveboxstream.uk/proxy/akram?mp=/stream//?type=http",
   "image": "http://tamilfmradios.com/images/radioaapkiawaaz.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Suvidha Radio",
   "url": "http://79.143.187.96:8053/live",
   "image": "http://tamilfmradios.com/images/suvidharadio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Urdu Radio",
   "url": "https://live.kwikmotion.com/qmcurduradiolive/urduradio/playlist.m3u8",
   "image": "http://tamilfmradios.com/images/urduradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Jaras",
   "url": "https://s5.voscast.com:9799/stream",
   "image": "http://tamilfmradios.com/images/radiojaras.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Shabnam Radio",
   "url": "http://stream.radiojar.com/2wkgztwd74zuv",
   "image": "http://tamilfmradios.com/images/shabnamradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "ENFX Radio",
   "url": "https://enfxradio.radioca.st/;",
   "image": "http://tamilfmradios.com/images/enfxradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Rapar RP 91.3 FM",
   "url": "http://audio-edge-es6pf.mia.g.radiomast.io/d7e8093b-6a7e-4442-a096-37f259cb7092",
   "image": "http://tamilfmradios.com/images/radiorapar.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "103 FM",
   "url": "https://s4.myradiostream.com/:14348/;",
   "image": "http://tamilfmradios.com/images/103fm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Fiji 2",
   "url": "http://peridot.streamguys.com:7150/RFTwo",
   "image": "http://tamilfmradios.com/images/radiofiji2.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Mirchi FM FIJI",
   "url": "https://peridot.streamguys1.com/MirchiFiji",
   "image": "http://tamilfmradios.com/images/mirchifm4.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Navtarang FIJI",
   "url": "https://stream.rcs.revma.com/5f56gd8a303vv",
   "image": "http://tamilfmradios.com/images/radionavtarang.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "BCB Radio",
   "url": "https://stream1.bcbradio.co.uk:8443/live128k.mp3",
   "image": "http://tamilfmradios.com/images/bcbradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Sunrise Radio London",
   "url": "http://direct.sharp-stream.com/sunriseradio.mp3",
   "image": "http://tamilfmradios.com/images/sunriseradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Sunrise Radio Bradford",
   "url": "https://stream1.themediasite.co.uk/8070/stream",
   "image": "http://tamilfmradios.com/images/sunriseradiobradford.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Jeeewan Dhaara",
   "url": "https://stream.radio.co/s82f023bab/listen",
   "image": "http://tamilfmradios.com/images/jeeewandhaara.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Indel Dhwani",
   "url": "http://103.38.14.134:8003/live",
   "image": "http://tamilfmradios.com/images/indeldhwani.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Awaaz FM",
   "url": "http://198.7.59.28:10006/;",
   "image": "http://tamilfmradios.com/images/awaazfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Amor FM",
   "url": "http://media155.streampartner.nl:8012/stream",
   "image": "http://tamilfmradios.com/images/amorfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Central",
   "url": "http://138.201.52.248:8459/stream",
   "image": "http://tamilfmradios.com/images/radiocentral.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Masala",
   "url": "http://akalmultimedia.net:8000/GDNSLDH",
   "image": "http://tamilfmradios.com/images/radiomasala.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Bakwas",
   "url": "https://stream.zeno.fm/9htu0k0vsuquv",
   "image": "http://tamilfmradios.com/images/radiobakwas.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Unity 101 Radio",
   "url": "http://live.canstream.co.uk:8000/unity24.mp3",
   "image": "http://tamilfmradios.com/images/unity101.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Hawamahal Radio",
   "url": "https://stream.zeno.fm/zzv69u7sz1zuv",
   "image": "http://tamilfmradios.com/images/hawamahalradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Alive 90.5 FM",
   "url": "https://playerservices.streamtheworld.com/api/livestream-redirect/2CCRAAC.aac",
   "image": "http://tamilfmradios.com/images/alivefm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "CVFM Radio",
   "url": "http://lyra.shoutca.st:8564/;",
   "image": "http://tamilfmradios.com/images/cvfmradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Bula Masti",
   "url": "https://c23.radioboss.fm:8076/stream",
   "image": "http://tamilfmradios.com/images/radiobulamasti.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Cina Radio 1650 AM",
   "url": "https://ice8.securenetsystems.net/CINA",
   "image": "http://tamilfmradios.com/images/cinaradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Taj FM",
   "url": "https://ice66.securenetsystems.net/TAJ?type=.mp3",
   "image": "http://tamilfmradios.com/images/tajfm.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Fusion Life Radio",
   "url": "http://c28.radioboss.fm:8046/stream",
   "image": "http://tamilfmradios.com/images/fusionliferadio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Radio Rishtey",
   "url": "http://185.105.4.53:8048/stream",
   "image": "http://tamilfmradios.com/images/radiorishtey.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Namaste Radio",
   "url": "https://stream.zeno.fm/48vsu7quycauv",
   "image": "http://tamilfmradios.com/images/namasteradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "West Indian Vibes Radio",
   "url": "https://s6.citrus3.com:8396/stream",
   "image": "http://tamilfmradios.com/images/wivrradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Pot Pourri Radio",
   "url": "http://ice3.securenetsystems.net/PPOURRI?type=.mp3",
   "image": "http://tamilfmradios.com/images/potpourriradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Dhantal Radio",
   "url": "http://dhantalradio.ca:8000/;",
   "image": "http://tamilfmradios.com/images/dhantalradio.webp"
 },
 {
   "category": "Hindi FM Radios",
   "name": "Win Radio 101",
   "url": "http://stream.radio.co/s9f46a9bb1/listen",
   "image": "http://tamilfmradios.com/images/winradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bolly Hits Radio",
   "url": "https://az13.yesstreaming.net:8450/bollyhitsradio192kbps",
   "image": "http://tamilfmradios.com/images/bollyhitsradio1.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Non Stop Hindi",
   "url": "http://s5.voscast.com:8216/stream",
   "image": "http://tamilfmradios.com/images/nonstophindi.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Badal",
   "url": "https://sp14.instainternet.com/8240/stream",
   "image": "http://tamilfmradios.com/images/radiobadal1.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Hotstar",
   "url": "https://mars.streamerr.co/8164/stream",
   "image": "https://tamilfmradios.com/images/radiohotstar.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Ashiqana",
   "url": "https://mars.streamerr.co/8154/stream",
   "image": "http://tamilfmradios.com/images/radioashiqanaa.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Lyca 90s Radio",
   "url": "https://listen-lycaradio.sharp-stream.com/lyca_radio_90s.mp3",
   "image": "http://tamilfmradios.com/images/lyca90s.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Gaana",
   "url": "https://sp14.instainternet.com/8044/stream",
   "image": "http://tamilfmradios.com/images/radiogaana.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Hindi Desi Bollywood Evergreen Hits",
   "url": "http://cast2.asurahosting.com:8569/stream",
   "image": "http://tamilfmradios.com/images/hdbeh.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Sunrise Hits",
   "url": "https://listen-sunriseradio.sharp-stream.com/529_sunrise_smooth_128_mp3",
   "image": "http://tamilfmradios.com/images/sunrisehitsuk.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "1FM Bombay Beats",
   "url": "https://strm112.1.fm/bombaybeats_mobile_mp3",
   "image": "http://tamilfmradios.com/images/bombaybeats.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Komal",
   "url": "http://sp14.instainternet.com:8226/stream",
   "image": "http://tamilfmradios.com/images/radiokomal.jpg"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Saavan",
   "url": "http://sp14.instainternet.com:8268/stream",
   "image": "http://tamilfmradios.com/images/radiosaavan.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Badal New Beats",
   "url": "https://stream.zeno.fm/uzq9fznb368uv",
   "image": "http://tamilfmradios.com/images/badalnewbeats.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "The Hit FM",
   "url": "https://djuplink.com/thehitfm.ogg",
   "image": "https://tamilfmradios.com/images/thehitfm.jpg"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Dostana",
   "url": "http://sp14.instainternet.com:8052/stream",
   "image": "http://tamilfmradios.com/images/radiodostana.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Bolly FM",
   "url": "http://stream.radiobollyfm.in:8201/stream",
   "image": "http://tamilfmradios.com/images/radiobollyfm1.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Namkin",
   "url": "http://malta2044.startdedicated.com:8888/stream",
   "image": "http://tamilfmradios.com/images/radionamkin.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Super Hitt",
   "url": "http://sp14.instainternet.com:8224/stream",
   "image": "http://tamilfmradios.com/images/radiosuperhitt.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Mirchi 90S Radio",
   "url": "http://194.49.53.85/uber/bollywood1990s/icecast.audio",
   "image": "http://tamilfmradios.com/images/mirchi90.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio JSR",
   "url": "http://198.7.59.28:8078/stream",
   "image": "https://tamilfmradios.com/images/radiojsr.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Retro Bollywood",
   "url": "https://stream.zeno.fm/v2zfmxef798uv",
   "image": "http://tamilfmradios.com/images/retrobollywood.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Club India Radio",
   "url": "https://streaming.live365.com/a76697",
   "image": "http://tamilfmradios.com/images/clubindiaradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Desi Zone",
   "url": "http://desizoneradio.com:8000/relay1",
   "image": "http://tamilfmradios.com/images/desizoneradioa.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Namkeen",
   "url": "http://malta2044.startdedicated.com:8134/stream",
   "image": "http://tamilfmradios.com/images/radionamkin.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio SN",
   "url": "http://sp14.instainternet.com:8222/stream",
   "image": "http://tamilfmradios.com/images/radiosn.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Indi Fun Radio",
   "url": "http://indifun.net:7000/;",
   "image": "http://tamilfmradios.com/images/indifun.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "New Hits Mixify Radio",
   "url": "https://server.mixify.in/listen/new_hits/radio.mp3",
   "image": "http://tamilfmradios.com/images/mixify.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Aaryan",
   "url": "https://stream.zeno.fm/vk9arlo3matuv",
   "image": "http://tamilfmradios.com/images/radioaaryan.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Shaan World",
   "url": "http://sp14.instainternet.com:8036/stream",
   "image": "http://tamilfmradios.com/images/radioshaanworld.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Deewane 90s",
   "url": "https://stream.zeno.fm/rm4i9pdex3cuv",
   "image": "http://tamilfmradios.com/images/radiodeewane.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Sandeep Sulhan Radio",
   "url": "https://streams.radio.co/s8b45f890f/listen",
   "image": "https://tamilfmradios.com/images/sandeepsulhanradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Ragini",
   "url": "http://malta2044.startdedicated.com:8090/stream",
   "image": "http://tamilfmradios.com/images/radioraagini.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bollywood 90s",
   "url": "https://stream.zeno.fm/fdgs82xkzhhvv",
   "image": "http://tamilfmradios.com/images/bollywood90s.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bollywood 2010's",
   "url": "http://194.49.53.85/uber-app/bollywood2010s/icecast.audio",
   "image": "http://tamilfmradios.com/images/br1.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Workout Radio",
   "url": "http://194.49.53.85/uber-app/sportifybollywood/icecast.audio",
   "image": "http://tamilfmradios.com/images/bollywoodworkout.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Mixify 90s Radio",
   "url": "https://server.mixify.in/listen/listen/radio.mp3",
   "image": "http://tamilfmradios.com/images/mixify.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Desi Mix",
   "url": "https://stream.zeno.fm/3dj3llmprhavv",
   "image": "http://tamilfmradios.com/images/desimix.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio 24",
   "url": "https://s7.everestcast.com:1155/stream",
   "image": "http://tamilfmradios.com/images/radio24.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bollywood FM AU",
   "url": "http://abm21.com.au:8000/CONTAINER116",
   "image": "http://tamilfmradios.com/images/bollywoodfm.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "SBS South Asian",
   "url": "http://sbs-ice.streamguys1.com/sbs-popdesi",
   "image": "http://tamilfmradios.com/images/sbssouthasian.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Prabhat",
   "url": "http://studio.radioprabhat.com:8020/radio.mp3",
   "image": "http://tamilfmradios.com/images/radioprabhatnew.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Pol Khol",
   "url": "http://85.25.185.202:8294/stream",
   "image": "https://tamilfmradios.com/images/radiopolkhol.jpg"
 },
 {
   "category": "Bollywood Radios",
   "name": "Deewane Sad Songs",
   "url": "https://stream.zeno.fm/yvqymrxdxi7vv",
   "image": "http://tamilfmradios.com/images/radiodeewane.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Baingan",
   "url": "https://stream.zeno.fm/eyxg23ky4x8uv",
   "image": "http://tamilfmradios.com/images/radiobaingan.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "India Beat Radio",
   "url": "https://stream.rcs.revma.com/hrcdg9ubv4uvv",
   "image": "http://tamilfmradios.com/images/indiabeat.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Love Radio",
   "url": "http://194.49.53.85/uber-app/lrbollywood/icecast.audio",
   "image": "http://tamilfmradios.com/images/loveradiobolly.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bolly Radio",
   "url": "https://carina.streamerr.co/stream/8206",
   "image": "http://tamilfmradios.com/images/bollyradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bollywood Now",
   "url": "http://194.49.53.85/uber-app/bollywoodnow/icecast.audio",
   "image": "http://tamilfmradios.com/images/br3.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bollywood Radio & Beyond",
   "url": "https://s6.yesstreaming.net/proxy/john1237?mp=/live",
   "image": "http://tamilfmradios.com/images/bollywoodradioandbeyond.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bollywood Diwali Party",
   "url": "http://194.49.53.85/uber-app/bollywooddiwali/icecast.audio",
   "image": "http://tamilfmradios.com/images/br2.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bollywood Dance",
   "url": "http://194.49.53.85/uber-app/bollywooddance/icecast.audio",
   "image": "http://tamilfmradios.com/images/bollywooddance.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "4 Lobos Bollywood Radio",
   "url": "http://puma.streemlion.com:4130/stream",
   "image": "http://tamilfmradios.com/images/4lobosbollywood.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio 44",
   "url": "https://main.smanelcast.com/radio/8030/radio.mp3",
   "image": "http://tamilfmradios.com/images/radio44.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Dosti Place",
   "url": "http://radio.dostiplace.com:9222/;",
   "image": "https://tamilfmradios.com/images/dostiplace.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Beat",
   "url": "http://strw3.openstream.co/564",
   "image": "http://tamilfmradios.com/images/radiobeathindi.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio FM Bollywood",
   "url": "https://s3.radio.co/s2f19d44d0/listen",
   "image": "http://tamilfmradios.com/images/radiofmbollywood.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Big Melodies",
   "url": "https://funasia.streamguys1.com/live9",
   "image": "http://tamilfmradios.com/images/bigmelodies.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "IWI FM",
   "url": "https://s2.myradiostream.com:29270/;",
   "image": "http://tamilfmradios.com/images/iwifm.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bollywood Love",
   "url": "http://194.49.53.85/uber-app/bollywoodlove/icecast.audio",
   "image": "http://tamilfmradios.com/images/br1.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Instrumental Music Radio",
   "url": "http://azuracast.vibesounds.in:8030/radio.mp3",
   "image": "http://tamilfmradios.com/images/instrumental.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Geet Radio",
   "url": "http://server.geetradio.com:8000/radio.mp3",
   "image": "http://tamilfmradios.com/images/geetradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Hits Bollywood",
   "url": "http://142.4.219.8:8255/stream",
   "image": "http://tamilfmradios.com/images/hitsofbollywoodnew.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Olive Club",
   "url": "http://playerservices.streamtheworld.com/api/livestream-redirect/RADIO_OLIVE_CLUB_S04_SC",
   "image": "http://tamilfmradios.com/images/radiooliveclub.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Zindagi Unplugged",
   "url": "http://us9.streamingpulse.com:7403/stream",
   "image": "http://tamilfmradios.com/images/rzunplugged.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bolly Vibes Radio",
   "url": "https://bollyvibes.radioca.st/stream",
   "image": "http://tamilfmradios.com/images/bollyvibes.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "New Hits of Bollywood",
   "url": "https://stream.zeno.fm/rqqps6cbe3quv",
   "image": "http://tamilfmradios.com/images/hitsofbollywood.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Desi Hits 2000",
   "url": "http://www.desizone.nl:8000/relay2",
   "image": "http://tamilfmradios.com/images/desihits2000a.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "90S Once Again",
   "url": "https://stream.zeno.fm/rm4i9pdex3cuv",
   "image": "http://tamilfmradios.com/images/90sonceagainradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "RZ Sizzling 90s",
   "url": "http://us9.streamingpulse.com:7425/stream",
   "image": "http://tamilfmradios.com/images/rz90s.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Nostalagic Bollywood 90s",
   "url": "http://www.desizone.nl:8000/relay3",
   "image": "http://tamilfmradios.com/images/bollywood90sa.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Exclusive Bollywood",
   "url": "http://streaming.exclusive.radio/er-app/bollywood/icecast.audio",
   "image": "http://tamilfmradios.com/images/exclusiveradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Bollywood Radio Love",
   "url": "http://194.49.53.85/uber-app/bollywoodlove/icecast.audio",
   "image": "http://tamilfmradios.com/images/bollywoodradio23.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "LIT Radio",
   "url": "http://peridot.streamguys.com:7150/Tarana2.aac",
   "image": "http://tamilfmradios.com/images/litradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "RZ Club DJ",
   "url": "http://us9.streamingpulse.com:7397/stream",
   "image": "http://tamilfmradios.com/images/rzclubdj.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Aasman Radio",
   "url": "http://aasman_radio.ice.infomaniak.ch/aasmanradio.mp3",
   "image": "http://tamilfmradios.com/images/aasmanradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Dance Asia FM",
   "url": "https://s1.citrus3.com:8124/stream",
   "image": "http://tamilfmradios.com/images/danceasiaradionew.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "RZ Romance",
   "url": "http://us9.streamingpulse.com:7466/stream",
   "image": "http://tamilfmradios.com/images/rzromance.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Himal Hindi Filmy",
   "url": "http://streaming.webhostnepal.com/8020/stream",
   "image": "http://tamilfmradios.com/images/himalradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "FNF FM Bollywood",
   "url": "http://192.99.8.192:5032/stream",
   "image": "http://tamilfmradios.com/images/fnffm.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Dil",
   "url": "https://us3.streamingpulse.com/ssl/radiodil2",
   "image": "http://tamilfmradios.com/images/radiodil.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Megazone Bollywood",
   "url": "http://vm65162.streamerr.co/listen/megazone_bollywood_/radio.mp3",
   "image": "http://tamilfmradios.com/images/megazonebollywood.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio City HIP HOP",
   "url": "http://69.162.124.24:8888/HipHop",
   "image": "http://tamilfmradios.com/images/radiocityhiphop.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Shruti",
   "url": "https://rs.suricloud.com/radio/8000/radio.mp3",
   "image": "http://tamilfmradios.com/images/radioshruti.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Abee Radio",
   "url": "https://stream.zeno.fm/3pb072s7hqzuv",
   "image": "http://tamilfmradios.com/images/abeeradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Awsm Radio",
   "url": "http://stream.radio.co/s9c44032cc/listen",
   "image": "http://tamilfmradios.com/images/awsmradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "RC Caprice",
   "url": "http://79.120.39.202:9089/;",
   "image": "http://tamilfmradios.com/images/radiorccaprice.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Caprice Indian Cinema",
   "url": "http://79.120.39.202:8000/indiancinema",
   "image": "http://tamilfmradios.com/images/radiorccaprice.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Mehefil Radio",
   "url": "http://mehefil.ddns.net/mehefil",
   "image": "http://tamilfmradios.com/images/mehefilradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "DJ CD Indian Radio",
   "url": "http://s7.voscast.com:10844/stream",
   "image": "http://tamilfmradios.com/images/djcdindianradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Meharban",
   "url": "https://stream.zeno.fm/1qhzc7v1xqzuv",
   "image": "http://tamilfmradios.com/images/radiomeharban.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Mashup 102 Radio",
   "url": "https://stream.mashup102.radio/listen/mashup102/radio.mp3",
   "image": "https://tamilfmradios.com/images/mashup102radio.jpg"
 },
 {
   "category": "Bollywood Radios",
   "name": "Caribbean Super Mix Radio",
   "url": "http://209.133.221.250:8063/;",
   "image": "http://tamilfmradios.com/images/csmr.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Josh FM",
   "url": "https://stream.zeno.fm/cm1fkgbv1ceuv",
   "image": "http://tamilfmradios.com/images/joshfm.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Hindi Music Radio",
   "url": "https://stream.zeno.fm/8e9q38tg7zquv",
   "image": "http://tamilfmradios.com/images/hindimusicradio.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Gana Bajao",
   "url": "https://stream.zeno.fm/uyzbn70kkuquv",
   "image": "http://tamilfmradios.com/images/ganabajao.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "103 Dil FM HD",
   "url": "https://s4.myradiostream.com/sc1/:14348/listen.mp3",
   "image": "http://tamilfmradios.com/images/dilfm.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Radio Chutney",
   "url": "https://streamer.radio.co/sf30c61bda/listen",
   "image": "http://tamilfmradios.com/images/radiochutney.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Indi Pop Hits",
   "url": "https://stream.zeno.fm/y3fy7bwb0mzuv",
   "image": "http://tamilfmradios.com/images/joshfmindipophits.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Masala Beats",
   "url": "http://usa10.fastcast4u.com:7070/;",
   "image": "http://tamilfmradios.com/images/masalabeats.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Fun X Desi",
   "url": "http://icecast.omroep.nl/funx-bb-mp3",
   "image": "http://tamilfmradios.com/images/indifun.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Akaash FM",
   "url": "http://stream.akaashfm.com:8000/live",
   "image": "http://tamilfmradios.com/images/akaashfm.webp"
 },
 {
   "category": "Bollywood Radios",
   "name": "Desi World Radio",
   "url": "https://stream.zeno.fm/4mbfcn4mf24tv",
   "image": "http://tamilfmradios.com/images/desiworld.webp"
 }
]

processed = []
for idx, station in enumerate(json_data, start=1):
    station["id"] = idx
    station["location"] = station.get("location", "Internet")
    processed.append(station)

with open("./app/src/main/assets/stations.json", "w") as f:
    json.dump(processed, f, indent=2)

print(f"Successfully processed {len(processed)} stations into ./app/src/main/assets/stations.json")

#!/bin/sh
# Synthetic test media (ffmpeg tone and colour-bar clips), never real files.
#   sh scripts/make-test-media.sh fixtures   -> app/src/test/resources/media (tiny files for the unit tests)
#   sh scripts/make-test-media.sh <dir>      -> a set for the emulator: videos with chapters, two audio
#                                               tracks and subtitles, a subtitle file beside a video, tagged
#                                               songs with and without covers, an M3U playlist, an HLS stream
set -eu
cd "$(dirname "$0")/.."
q="-hide_banner -loglevel error -y"
meta() {
    f=$1
    cat > "$f" <<'M'
;FFMETADATA1
title=Chapters test
[CHAPTER]
TIMEBASE=1/1000
START=0
END=2000
title=Opening
[CHAPTER]
TIMEBASE=1/1000
START=2000
END=4000
title=Middle part
[CHAPTER]
TIMEBASE=1/1000
START=4000
END=6000
title=The end
M
}
if [ "${1:-}" = fixtures ]; then
    out=app/src/test/resources/media
    mkdir -p "$out"
    t=$(mktemp -d)
    meta "$t/meta.txt"
    ffmpeg $q -f lavfi -i "color=c=blue:s=32x32:d=6:r=5" -i "$t/meta.txt" -map_metadata 1 -map_chapters 1 -c:v libx264 -preset ultrafast -crf 51 "$out/chapters.mkv"
    ffmpeg $q -f lavfi -i "color=c=red:s=32x32:d=6:r=5" -i "$t/meta.txt" -map_metadata 1 -map_chapters 1 -c:v libx264 -preset ultrafast -crf 51 "$out/chapters.mp4"
    ffmpeg $q -f lavfi -i "color=c=green:s=32x32:d=1:r=5" -c:v libx264 -preset ultrafast -crf 51 "$out/nochapters.mp4"
    rm -rf "$t"
    ls -l "$out"
    exit 0
fi
out=${1:?output folder}
mkdir -p "$out/Movies/Test" "$out/Music/Synth Band/First Album" "$out/Music/Solo" "$out/Download"
meta "$out/meta.txt"
# H.264 with chapters, two audio tracks (English 440 Hz, Dutch 660 Hz) and two subtitle tracks.
cat > "$out/en.srt" <<'S'
1
00:00:01,000 --> 00:00:04,000
English subtitle one

2
00:00:05,000 --> 00:00:09,000
English subtitle two
S
cat > "$out/nl.srt" <<'S'
1
00:00:01,000 --> 00:00:04,000
Nederlandse ondertitel een

2
00:00:05,000 --> 00:00:09,000
Nederlandse ondertitel twee
S
ffmpeg $q -f lavfi -i "testsrc2=s=1280x720:d=30:r=25" -f lavfi -i "sine=f=440:d=30" -f lavfi -i "sine=f=660:d=30" \
    -i "$out/en.srt" -i "$out/nl.srt" -i "$out/meta.txt" \
    -map 0 -map 1 -map 2 -map 3 -map 4 -map_metadata 5 -map_chapters 5 \
    -c:v libx264 -preset veryfast -pix_fmt yuv420p -c:a aac -c:s srt \
    -metadata:s:a:0 language=eng -metadata:s:a:1 language=nld -metadata:s:s:0 language=eng -metadata:s:s:1 language=nld \
    "$out/Movies/Test/Bars with chapters.mkv"
# HEVC MP4 with chapters.
ffmpeg $q -f lavfi -i "smptebars=s=1280x720:d=20:r=25" -f lavfi -i "sine=f=330:d=20" -i "$out/meta.txt" -map 0 -map 1 -map_chapters 2 \
    -c:v libx265 -preset ultrafast -tag:v hvc1 -pix_fmt yuv420p -c:a aac "$out/Movies/Test/Colour bars HEVC.mp4"
# VP9 WebM with a subtitle file beside it.
ffmpeg $q -f lavfi -i "mandelbrot=s=640x360:r=25" -f lavfi -i "sine=f=550:d=15" -t 15 -c:v libvpx-vp9 -deadline realtime -cpu-used 8 -b:v 300k -c:a libopus "$out/Movies/Test/Fractal.webm"
cp "$out/en.srt" "$out/Movies/Test/Fractal.en.srt"
# A portrait clip.
ffmpeg $q -f lavfi -i "testsrc=s=360x640:d=10:r=25" -f lavfi -i "sine=f=880:d=10" -c:v libx264 -preset veryfast -pix_fmt yuv420p -c:a aac "$out/Movies/Portrait.mp4"
# Tagged songs: an album of three with a cover, a single without one.
ffmpeg $q -f lavfi -i "color=c=0xE879F9:s=300x300:d=1" -frames:v 1 "$out/cover.jpg"
for n in 1 2 3; do
    f=$((200 + n * 110))
    ffmpeg $q -f lavfi -i "sine=f=$f:d=$((20 + n * 5))" -i "$out/cover.jpg" -map 0 -map 1 -c:a libmp3lame -q:a 6 -c:v mjpeg -disposition:v attached_pic \
        -id3v2_version 3 -metadata title="Tone number $n" -metadata artist="Synth Band" -metadata album_artist="Synth Band" -metadata album="First Album" \
        -metadata track="$n/3" -metadata date=2024 -metadata genre=Electronic "$out/Music/Synth Band/First Album/0$n Tone number $n.mp3"
done
ffmpeg $q -f lavfi -i "sine=f=523:d=18" -c:a flac -metadata title="Lonely C" -metadata artist="Solo Sine" -metadata album="Singles" -metadata genre=Ambient -metadata date=2023 "$out/Music/Solo/Lonely C.flac"
ffmpeg $q -f lavfi -i "sine=f=392:d=660" -c:a libopus -b:a 24k -metadata title="Long talk" -metadata artist="Podcast Person" -metadata album="Talks" -metadata genre=Podcast "$out/Music/Solo/Long talk.opus"
printf '#EXTM3U\n#PLAYLIST:Test list\n#EXTINF:30,Synth Band - Tone number 1\nSynth Band/First Album/01 Tone number 1.mp3\n#EXTINF:18,Lonely C\nSolo/Lonely C.flac\n' > "$out/Music/Test list.m3u"
# HLS for a local server (python3 -m http.server --bind 127.0.0.1 <port> in $out/hls; 10.0.2.2 from the emulator).
mkdir -p "$out/hls"
ffmpeg $q -f lavfi -i "testsrc2=s=854x480:d=30:r=25" -f lavfi -i "sine=f=440:d=30" -c:v libx264 -preset veryfast -pix_fmt yuv420p -c:a aac \
    -f hls -hls_time 4 -hls_playlist_type vod "$out/hls/stream.m3u8"
rm -f "$out/meta.txt" "$out/en.srt" "$out/nl.srt"
echo "test media in $out"

#!/bin/sh
# Mixage : la musique s'efface sous la voix, puis mise au niveau -14 LUFS
set -e
VP="aecho=0.9:0.5:23|37:0.05|0.035,pan=stereo|c0=c0|c1=c0"
G="[0]$VP,volume=1.25[v];[v]asplit=3[v1][v2][v3];[1]equalizer=f=2200:t=q:w=1:g=-3,volume=${MUS:-0.55}[m];[2]volume=0.62[e];[m][v2]sidechaincompress=threshold=0.018:ratio=8:attack=25:release=380:makeup=1[md];[e][v3]sidechaincompress=threshold=0.04:ratio=2.5:attack=10:release=200[ed];[md]asplit[md1][md2];[v1][md1][ed]amix=inputs=3:normalize=0:duration=longest[x];[md2]anull[mm]"
ffmpeg -v error -y -i voix.wav -i musique.wav -i effets.wav -filter_complex "$G" -map "[x]" -c:a pcm_f32le brut.wav -map "[mm]" -c:a pcm_s16le fond.wav
M=$(ffmpeg -hide_banner -i brut.wav -af loudnorm=I=-14:TP=-1.5:LRA=9:print_format=json -f null - 2>&1 | grep -A20 '{')
g(){ echo "$M" | grep "\"$1\"" | cut -d'"' -f4; }
ffmpeg -v error -y -i brut.wav -af "loudnorm=I=-14:TP=-1.5:LRA=9:measured_I=$(g input_i):measured_TP=$(g input_tp):measured_LRA=$(g input_lra):measured_thresh=$(g input_thresh):offset=$(g target_offset),aresample=48000" mix.wav
ffmpeg -v error -y -i voix.wav -af "$VP,loudnorm=I=-16:TP=-1.5,aresample=48000" -b:a 256k ../VOICEOVER_FR.mp3

#!/bin/sh
# Mixage : la musique s'efface sous la voix, puis mise au niveau -14 LUFS. Sorties : mix.wav, sansmusique.wav, narration
set -e
VP="aecho=0.9:0.5:23|37:0.05|0.035,pan=stereo|c0=c0|c1=c0"
G="[0]$VP,volume=1.25,asplit=4[v1][v2][v3][v4];[1]equalizer=f=2200:t=q:w=1:g=-3,volume=${MUS:-0.36}[m];[2]volume=0.42[e];[m][v2]sidechaincompress=threshold=0.012:ratio=10:attack=12:release=420:makeup=1[md];[e][v3]sidechaincompress=threshold=0.03:ratio=4:attack=10:release=200,asplit[e1][e2];[v1]anull[vv];[vv][md][e1]amix=inputs=3:normalize=0:duration=longest[x];[v4][e2]amix=inputs=2:normalize=0:duration=longest[y]"
ffmpeg -v error -y -i voix.wav -i musique.wav -i effets.wav -filter_complex "$G" -map "[x]" -c:a pcm_f32le brut.wav -map "[y]" -c:a pcm_f32le brut2.wav
N(){ M=$(ffmpeg -hide_banner -i $1 -af loudnorm=I=$3:TP=-1.5:LRA=9:print_format=json -f null - 2>&1 | grep -A20 '{')
g(){ echo "$M" | grep "\"$1\"" | cut -d'"' -f4; }
ffmpeg -v error -y -i $1 -af "loudnorm=I=$3:TP=-1.5:LRA=9:measured_I=$(g input_i):measured_TP=$(g input_tp):measured_LRA=$(g input_lra):measured_thresh=$(g input_thresh):offset=$(g target_offset),aresample=48000" $2; }
N brut.wav mix.wav -14; N brut2.wav sansmusique.wav -15
ffmpeg -v error -y -i voix.wav -af "$VP,loudnorm=I=-16:TP=-1.5,aresample=48000" -b:a 256k ../NARRATION_FR.mp3
# fond seul (musique et effets tels qu'entendus sous la voix), pour le controle d'intelligibilite
ffmpeg -v error -y -i voix.wav -i musique.wav -i effets.wav -filter_complex "$(echo "$G" | sed 's/\[v1\]anull/[v1]volume=0/')" -map "[x]" -c:a pcm_f32le fond.wav -map "[y]" -f null -

#!/bin/sh
# Assemble images et mixage dans la video finale (H.264, compatible TikTok, Reels, Shorts)
ffmpeg -v error -y -framerate 30 -i ${1:-images}/%05d.jpg -i mix.wav -vf "scale=in_range=pc:out_range=tv:out_color_matrix=bt709,noise=alls=2:allf=t,format=yuv420p" -c:v libx264 -preset ${PRE:-medium} -crf 17 -maxrate 18M -bufsize 30M -profile:v high -level 4.2 -bf 2 -g 60 -colorspace bt709 -color_primaries bt709 -color_trc bt709 -color_range tv -c:a aac -b:a 256k -ar 48000 -shortest -movflags +faststart ../SOC_ACADEMY_FINAL.mp4

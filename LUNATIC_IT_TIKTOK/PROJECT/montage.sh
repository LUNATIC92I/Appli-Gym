#!/bin/sh
# montage.sh images son nom : video H.264 compatible TikTok, Reels et WhatsApp
ffmpeg -v error -y -framerate 30 -i $1/%05d.jpg -i $2 -vf "scale=in_range=pc:out_range=tv:out_color_matrix=bt709,noise=alls=2:allf=t,format=yuv420p" -c:v libx264 -preset medium -crf 18 -maxrate 14M -bufsize 24M -profile:v high -level 4.2 -bf 2 -g 60 -colorspace bt709 -color_primaries bt709 -color_trc bt709 -color_range tv -c:a aac -b:a 256k -ar 48000 -shortest -movflags +faststart ../$3.mp4

#!/bin/sh
# Sans musique (image identique, piste son differente) et version allegee pour WhatsApp (moins de 16 Mo)
ffmpeg -v error -y -i ../LUNATIC_IT_TIKTOK_FINAL.mp4 -i sansmusique.wav -map 0:v -map 1:a -c:v copy -c:a aac -b:a 256k -ar 48000 -shortest -movflags +faststart ../LUNATIC_IT_TIKTOK_SANS_MUSIQUE.mp4 &
ffmpeg -v error -y -i ../LUNATIC_IT_TIKTOK_FINAL.mp4 -vf hqdn3d=2:1.5:3:3 -c:v libx264 -preset medium -crf 24 -maxrate 2100k -bufsize 4200k -profile:v high -pix_fmt yuv420p -g 60 -c:a aac -b:a 128k -movflags +faststart ../LUNATIC_IT_WHATSAPP.mp4 &
wait

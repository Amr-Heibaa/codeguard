"""Mux the Playwright WebM with timed narration into the CG-50 MP4.
Usage (from the recording dir): python mux.py <ffmpeg.exe>"""
import glob, json, subprocess, sys

ff = sys.argv[1]
tl = json.load(open('timeline.json'))
vid = glob.glob('video/*.webm')[0]
args = [ff, '-y', '-v', 'error', '-i', vid]
parts = ['[0:v]scale=1920:1080:flags=lanczos,setsar=1[vout]']
for i, s in enumerate(tl):
    args += ['-i', f"narration/{s['id']}.wav"]
    ms = int((s['start'] + 0.3) * 1000)
    parts.append(f"[{i+1}:a]adelay={ms}|{ms},aresample=48000[a{i}]")
mix = ''.join(f'[a{i}]' for i in range(len(tl))) + f'amix=inputs={len(tl)}:normalize=0,loudnorm=I=-16:TP=-1.5[aout]'
args += ['-filter_complex', ';'.join(parts) + ';' + mix, '-map', '[vout]', '-map', '[aout]',
         '-c:v', 'libx264', '-preset', 'medium', '-crf', '20', '-pix_fmt', 'yuv420p', '-r', '30',
         '-c:a', 'aac', '-b:a', '160k', '-ar', '48000', '-movflags', '+faststart', '-shortest',
         '-metadata', 'title=CodeGuard CG-50 release-candidate demo (main bc78e8d)', 'muxed.mp4']
subprocess.check_call(args)

# Slide 12 was corrected after recording (its old text named the recorder blocker), so the
# static closing slide is overlaid from 323.5 s, just before segment 10 starts. Audio is copied.
subprocess.check_call([ff, '-y', '-v', 'error', '-i', 'muxed.mp4', '-loop', '1', '-i', 'slide12.png',
    '-filter_complex', "[1:v]format=yuv420p[s];[0:v][s]overlay=0:0:enable='gte(t,323.5)':shortest=1[v]",
    '-map', '[v]', '-map', '0:a', '-c:v', 'libx264', '-preset', 'medium', '-crf', '20', '-pix_fmt', 'yuv420p',
    '-r', '30', '-c:a', 'copy', '-movflags', '+faststart',
    '-metadata', 'title=CodeGuard CG-50 release-candidate demo (main bc78e8d)', 'CG-50_CodeGuard_Demo.mp4'])

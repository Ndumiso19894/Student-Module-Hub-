import subprocess,time,xml.etree.ElementTree as ET,re,wave
import numpy as np
A=["adb"]
def run(args,check=False):
 return subprocess.run(args,check=check,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
def sh(*args): run(A+["shell"]+list(args))
def click(label,seconds=8):
 end=time.time()+seconds
 while time.time()<end:
  sh("uiautomator","dump","/sdcard/u.xml")
  run(A+["pull","/sdcard/u.xml","/tmp/u.xml"])
  try:
   root=ET.parse("/tmp/u.xml").getroot()
   for n in root.iter("node"):
    if label.lower() in (n.get("text","")+" "+n.get("content-desc","")).lower():
     m=re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",n.get("bounds",""))
     if m:
      x1,y1,x2,y2=map(int,m.groups()); sh("input","tap",str((x1+x2)//2),str((y1+y2)//2)); return True
  except Exception: pass
  time.sleep(.6)
 print("Not found",label); return False
def music():
 sr=44100; dur=90; t=np.arange(sr*dur)/sr
 beat=60/96; bar=beat*4
 chords=[[261.63,329.63,392],[196,246.94,293.66],[220,261.63,329.63],[174.61,220,261.63]]
 bi=(t//bar).astype(int)%4
 y=np.zeros(len(t),dtype=np.float32)
 for j in range(3):
  f=np.array([chords[k][j] for k in bi]); p=2*np.pi*np.cumsum(f)/sr
  y+=.07/(j+1)**.4*np.sin(p)+.015*np.sin(2*p)
 age=np.mod(t,beat/2); ix=np.floor(t/(beat/2)).astype(int)%4
 notes=np.array([chords[k][i%3] for k,i in zip(bi,ix)])*2
 y+=.05*np.exp(-age*5)*np.sin(2*np.pi*notes*t)
 y*=np.clip(np.minimum(t/2,(dur-t)/3),0,1); y=np.tanh(y*2)*.7
 pcm=(np.column_stack((y,y))*32767).astype("<i2")
 with wave.open("background-music.wav","wb") as w:
  w.setnchannels(2);w.setsampwidth(2);w.setframerate(sr);w.writeframes(pcm.tobytes())
def captions():
 cues=[(0,5,"STUDENT MODULE HUB"),(6,13,"Your study space, organised."),(15,24,"Demo sign-in • demo.student@example.com • password: DEMO-ONLY"),(26,36,"Your dashboard at a glance"),(39,53,"Browse your study modules"),(56,70,"Open a module to find its materials"),(72,83,"Study guides and assignments, together"),(85,90,"LEARN. ACCESS. SUCCEED.")]
 def ts(v): return f"00:00:{int(v):02d},000"
 with open("walkthrough-captions.srt","w") as f:
  for i,(a,b,txt) in enumerate(cues,1): f.write(f"{i}\n{ts(a)} --> {ts(b)}\n{txt}\n\n")
sh("wm","size","1080x1920");sh("wm","density","420")
sh("settings","put","global","sysui_demo_allowed","1")
sh("am","broadcast","-a","com.android.systemui.demo","-e","command","enter")
sh("am","broadcast","-a","com.android.systemui.demo","-e","command","clock","-e","hhmm","0941")
sh("am","broadcast","-a","com.android.systemui.demo","-e","command","battery","-e","level","87","-e","plugged","false")
sh("am","broadcast","-a","com.android.systemui.demo","-e","command","wifi","-e","show","true","-e","level","3")
sh("am","broadcast","-a","com.android.systemui.demo","-e","command","mobile","-e","show","true","-e","level","4")
sh("am","force-stop","org.studentmodulehub.app")
sh("am","start","-n","org.studentmodulehub.app/.MainActivity")
time.sleep(4)
rec=subprocess.Popen(A+["shell","screenrecord","--bit-rate","10000000","--time-limit","100","/sdcard/smh-walkthrough.mp4"],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
time.sleep(3)
click("Skip introduction",12);time.sleep(2)
click("Student sign in",10);time.sleep(9)
# Fictional credentials are shown as an on-screen caption; they are never sent to the authentication service.
sh("am","force-stop","org.studentmodulehub.app")
sh("am","start","-n","org.studentmodulehub.app/.MainActivity","--ez","smh_demo_mode","true")
time.sleep(12);click("Modules",10);time.sleep(8)
click("FOR3701",10);time.sleep(12)
sh("cmd","notification","post","-t","Study reminder","smh-demo","Your study space is ready.")
time.sleep(5);sh("input","keyevent","4");time.sleep(5);click("Home",8);time.sleep(16)
try: rec.wait(timeout=20)
except subprocess.TimeoutExpired: rec.terminate(); rec.wait()
run(A+["pull","/sdcard/smh-walkthrough.mp4","walkthrough-raw.mp4"],True)
music();captions()

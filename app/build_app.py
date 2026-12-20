import os, subprocess, sys, zipfile

base = '/var/minis/workspace/aj/app'
QEMU = ['qemu-x86_64', '-L', '/tmp/aapt2x/sysroot', '/tmp/aapt2x/android-15/aapt2']
ANDROID_JAR = '/tmp/plat/android-35/android.jar'
D8 = '/tmp/bt35/android-15/lib/d8.jar'
APKSIGNER = '/tmp/bt35/android-15/lib/apksigner.jar'

def run(cmd, name):
    r = subprocess.run(cmd, capture_output=True, text=True)
    print(name, 'rc', r.returncode)
    if r.returncode != 0:
        print(r.stdout[-1500:])
        print(r.stderr[-1500:])
        sys.exit(1)
    return r

# 1. javac
outcls = base + '/classes'
os.makedirs(outcls, exist_ok=True)
srcs = []
for r, d, fs in os.walk(base + '/src'):
    for f in fs:
        if f.endswith('.java'):
            srcs.append(os.path.join(r, f))
run(['javac', '--release', '8', '-cp', ANDROID_JAR, '-d', outcls] + srcs, 'javac')

# 2. d8
outdex = base + '/dex'
os.makedirs(outdex, exist_ok=True)
classes = []
for r_, d_, fs in os.walk(outcls):
    for f in fs:
        if f.endswith('.class'):
            classes.append(os.path.join(r_, f))
run(['java', '-cp', D8, 'com.android.tools.r8.D8', '--release', '--min-api', '24',
     '--lib', ANDROID_JAR, '--output', outdex] + classes, 'd8')

# 3. aapt2 compile + link
if os.path.exists(base + '/compiled.zip'):
    os.remove(base + '/compiled.zip')
run(QEMU + ['compile', '--dir', base + '/res', '-o', base + '/compiled.zip'], 'aapt2 compile')
if os.path.exists(base + '/base.apk'):
    os.remove(base + '/base.apk')
run(QEMU + ['link', '-o', base + '/base.apk', '-I', ANDROID_JAR,
            '--manifest', base + '/AndroidManifest.src.xml', base + '/compiled.zip'], 'aapt2 link')

# 4. append classes.dex to base.apk (keeps resources.arsc alignment)
uns = base + '/unsigned.apk'
if os.path.exists(uns):
    os.remove(uns)
with open(base + '/base.apk', 'rb') as f:
    raw = f.read()
with open(uns, 'wb') as f:
    f.write(raw)
z = zipfile.ZipFile(uns, 'a', zipfile.ZIP_DEFLATED)
z.write(outdex + '/classes.dex', 'classes.dex')
z.close()
print('packaged', os.path.getsize(uns))

# 5. sign
signed = base + '/hjq-lite.apk'
if os.path.exists(signed):
    os.remove(signed)
run(['java', '-jar', APKSIGNER, 'sign', '--ks', '/tmp/lcs.jks', '--ks-pass', 'pass:android',
     '--key-pass', 'pass:android', '--v1-signing-enabled', 'true', '--v2-signing-enabled', 'true',
     '--min-sdk-version', '24', '--out', signed, uns], 'sign')
print('size', os.path.getsize(signed))

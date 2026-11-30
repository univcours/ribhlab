"""RivoTalk alpha14: resolve Play Console DEX obfuscation=0% and old fragment SDK.
Applies strictly AFTER alpha13 help. Release-only R8, safe default optimized rules,
current stable AndroidX Fragment and resource shrinking.
"""
from pathlib import Path
import sys
root = Path(sys.argv[1]) / "app"
gradle = root / "build.gradle.kts"

def exact(old, new):
    src = gradle.read_text(encoding="utf-8")
    n=src.count(old)
    assert n==1,("Expected exactly one build.gradle.kts match",old,n)
    gradle.write_text(src.replace(old,new),encoding="utf-8")

exact("versionCode = 13", "versionCode = 14")
exact("versionName = \"0.1.0-alpha13\"","versionName = \"0.1.0-alpha14\"")
exact("buildTypes { release { isMinifyEnabled = false } }",
      """buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }""")
# AndroidX Fragment is supplied transitively by Play/Jetpack.
# Declare a direct minimum stable version to let Gradle resolve the graph consistently.
exact('    implementation("androidx.activity:activity-compose:1.11.0")',
      '    implementation("androidx.activity:activity-compose:1.11.0")\n'
      '    implementation("androidx.fragment:fragment:1.9.1")')

rules = root/"proguard-rules.pro"
if rules.exists():
    existing=rules.read_text(encoding="utf-8")
    assert "-dontobfuscate" not in existing and "-dontshrink" not in existing and "-dontoptimize" not in existing, "R8 was disabled in existing rules"
else:
    rules.write_text("""# RivoTalk release: favor AGP/R8 optimized default rules.
# Android manifest component classes are protected automatically by AGP.
# Google Mobile Ads and UMP use their library consumer ProGuard rules.
# Avoid broad keep rules that defeat the Play obfuscation/shrinking score.
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
""",encoding="utf-8")

assert "isMinifyEnabled = true" in gradle.read_text()
assert "isShrinkResources = true" in gradle.read_text()
assert '"androidx.fragment:fragment:1.9.1"' in gradle.read_text()
print("RIVOTALK_ALPHA14_R8_AND_FRAGMENT_PATCH_OK: versionCode14, R8 optimized release, resource shrinker, Fragment 1.9.1")

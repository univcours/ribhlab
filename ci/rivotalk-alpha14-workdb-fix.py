"""Protect only WorkManager/Room reflective constructors in optimized RivoTalk alpha14.
Applied after ci/rivotalk-alpha14-r8-fragment.py. The signed R8 build crashed
before MainActivity with 'Failed to create an instance of androidx.work.impl.WorkDatabase'.
Preserve required reflection surfaces while keeping R8 and resource shrinking ON.
"""
from pathlib import Path
import sys
root=Path(sys.argv[1])/"app"
rules=root/"proguard-rules.pro"
gradle=root/"build.gradle.kts"
assert rules.is_file(), "R8 rules must already exist"
assert 'isMinifyEnabled = true' in gradle.read_text(encoding='utf-8')
assert 'isShrinkResources = true' in gradle.read_text(encoding='utf-8')
contents=rules.read_text(encoding='utf-8')
assert 'androidx.work.impl.WorkDatabase_Impl' not in contents, "Fix already applied"
extra="""\n# Room creates WorkDatabase_Impl reflectively; R8 full mode may strip
# its zero-argument constructor. Keep ONLY this generated WorkManager
# implementation, not the whole application or general Room classes.
-keep class androidx.work.impl.WorkDatabase_Impl { *; }

# WorkManager creates mergers by class name; keep their public
# zero-argument constructors for scheduled jobs.
-keep class * extends androidx.work.InputMerger { public <init>(); }
"""
rules.write_text(contents+extra,encoding='utf-8')
final=rules.read_text(encoding='utf-8')
assert "WorkDatabase_Impl { *; }" in final
assert "InputMerger { public <init>(); }" in final
assert "-dontobfuscate" not in final and "-dontshrink" not in final
print("RIVOTALK_ALPHA14_WORKDB_R8_REFLECTION_FIX_APPLIED=TRUE")

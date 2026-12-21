# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in android-sdk/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

-dontobfuscate
#-renamesourcefileattribute SourceFile
#-keepattributes SourceFile,LineNumberTable

# Keep all app code: native code looks up JniResult and other classes by name,
# and plugins/intents reach classes by name. Only library code gets shrunk.
-keep class com.termux.** { *; }
-keep class com.newtermux.** { *; }
-keepattributes SourceFile,LineNumberTable

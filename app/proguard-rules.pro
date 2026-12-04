# R8 rules for TVControl release builds.
#
# The libraries in use (AndroidX, Compose, DataStore, Play Billing, OkHttp, AndroidSVG) ship their
# own keep rules. The app itself uses no reflection or serialization by class name, so it needs
# no extra keep rules here.

# Keep file and line numbers so Play Console crash reports point at the right code.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# OkHttp's optional TLS providers aren't used on Android.
-dontwarn org.bouncycastle.jsse.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

# RosKasa R8 / ProGuard rules

# Preserve line numbers for deobfuscated Google Play crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ksoap2-android / kxml2 / xmlpull (legacy SOAP library without consumer rules)
-keep class org.ksoap2.** { *; }
-keep class org.kxml2.** { *; }
-keep class org.xmlpull.** { *; }
-dontwarn org.ksoap2.**
-dontwarn org.kxml2.**
-dontwarn org.xmlpull.**

# ksoap2-android pulls unused okhttp-urlconnection 3.x against okhttp 4.12.0
-dontwarn okhttp3.internal.Version
-dontwarn okhttp3.internal.http.HttpDate
-dontwarn okhttp3.internal.http.UnrepeatableRequestBody

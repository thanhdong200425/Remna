# R8 rules of the Remnas app, for the release build.
#
# Retrofit, OkHttp, kotlinx.serialization, Hilt, Firebase, Play Billing and the other libraries
# ship their own rules inside their AAR or JAR files. Add a rule here only for code of this app
# that R8 cannot see is used, and write why next to it.

# Crashlytics: keep file names and line numbers, so a crash report points to the right line after
# the mapping file is applied. The source file name is replaced, so the APK shows no real names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Crashlytics: keep the names of exception classes, so a report shows which exception happened.
-keep public class * extends java.lang.Exception

# Play In-App Review (vc11, 2026-12-03): review-ktx refers to this Play services annotation, which
# the app does not ship. It is an annotation only, so R8 can ignore it. Without this rule the release
# build fails with "Missing class".
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite

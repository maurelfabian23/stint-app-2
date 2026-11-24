# Stint release rules (R8 full mode).
#
# kotlinx.serialization, Room, Hilt/Dagger, Firebase, Coil and OkHttp ship their own consumer rules,
# so nothing is kept here for them. Add a rule only for a failure that R8 or a crash report shows.

# Generics and annotations read reflectively (Ktor, Hilt, kotlinx.serialization).
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Readable stack traces in crash reports: keep line numbers, hide the source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Ktor references JVM-only classes that do not exist on Android.
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn javax.management.**

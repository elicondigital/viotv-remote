# VioTV release keep rules. Protocol codecs are plain Kotlin with no reflection.
-keep class org.bouncycastle.** { *; }
-keep class org.bouncycastle.jce.provider.BouncyCastleProvider { *; }
-keep class org.bouncycastle.jcajce.provider.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**
-keep class dev.tvhome.remote.protocol.** { *; }
-keep class dev.tvhome.remote.pairing.** { *; }
-keep class dev.tvhome.remote.service.** { *; }
-keep class dev.tvhome.remote.tile.** { *; }

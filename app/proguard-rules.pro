# Release rules. Minification is off by default; these make turning it on safe.
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**
-dontwarn javax.xml.**
-dontwarn org.apache.**
-keep class org.safaltakiudaan.udaan.AudioItem { *; }
-keep class org.safaltakiudaan.udaan.Tutorial { *; }
-keepattributes *Annotation*,Signature,InnerClasses

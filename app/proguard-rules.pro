# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Proteger data classes usadas com Firestore/Gson
-keep class com.ap.pautaa.escola.escola.Escola { *; }
-keep class com.ap.pautaa.sala.Sala { *; }
-keep class com.ap.pautaa.escola.ProfessorStory { *; }
-keep class com.ap.pautaa.payment.** { *; }
-keep class com.ap.pautaa.entity.** { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.itextpdf.** { *; }
-dontwarn com.itextpdf.**

# ── Navigation Compose (kotlinx.serialization) — rotas do NavHost ──
# Sem isto, o R8 pode ofuscar/remover as classes de rota tipada
# (@Serializable object/data class em Routes.kt) e o app crasha em
# release ao navegar: "Serializer for class 'X' is not found".
-keep,includedescriptorclasses class com.ap.pautaa.main.navigation.** { *; }

-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class **$$serializer { *; }
-keepclassmembers class ** {
    *** Companion;
}
-keepclasseswithmembers class ** {
    kotlinx.serialization.KSerializer serializer(...);
}
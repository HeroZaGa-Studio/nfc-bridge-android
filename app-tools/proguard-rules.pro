# Mantener optimización y recorte de R8 (velocidad y tamaño) desactivando
# la ofuscación de identificadores para conservar stack traces legibles y
# reducir falsos positivos heurísticos en APKs distribuidos fuera de Play Store.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,Exceptions,*Annotation*

# Conservar puntos de entrada Android, modelos kotlinx.serialization y símbolos @Keep
-keep class * extends android.app.Activity
-keep class * extends android.app.Service
-keep class * extends android.content.BroadcastReceiver
-keep class * extends android.nfc.cardemulation.HostApduService
-keep class * extends android.service.quicksettings.TileService
-keep @kotlinx.serialization.Serializable class com.nfcbridge.** { *; }
-keepclassmembers class com.nfcbridge.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * {
    @androidx.annotation.Keep <methods>;
    @androidx.annotation.Keep <fields>;
}

# APIs de reflection del sistema Android usadas de forma segura
-dontwarn android.os.SystemProperties
-dontwarn android.provider.MiuiSettings$System

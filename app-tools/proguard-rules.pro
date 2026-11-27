# Mantener optimizacion y recorte de R8 (velocidad y tamano) desactivando
# la ofuscacion de identificadores para conservar stack traces legibles y
# reducir falsos positivos heuristicos en APKs distribuidos fuera de Play Store.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,Exceptions,*Annotation*

# Clases propias accedidas por reflexion / Compose / Serialization / Service
-keep class com.nfcbridge.** { *; }
-keep @kotlinx.serialization.Serializable class com.nfcbridge.** { *; }

# APIs de reflection del sistema Android usadas de forma segura
-dontwarn java.lang.management.**
-dontwarn android.os.SystemProperties
-dontwarn android.provider.MiuiSettings$System

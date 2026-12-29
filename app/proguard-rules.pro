# 保留需要反射/JSON 的类（当前未开启混淆，规则仅作后备）
-keep class com.outlookmanager.app.data.** { *; }
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature, Exceptions

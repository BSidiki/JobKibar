# Lus par Flutter en version release seulement, où R8 retire le code qui lui semble inutile.
#
# WorkManager, apporté par AdMob, crée ces classes par réflexion. Ses propres règles les gardent sans leur constructeur, ce que
# R8 n'ajoute plus de lui-même depuis Android Gradle Plugin 9 : l'application s'arrêtait à l'ouverture.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.InputMerger { <init>(); }

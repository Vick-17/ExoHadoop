# Data Profiling MapReduce – Présentation étape par étape

## 1. Objectif
Profiler un fichier CSV de transactions (TransactionID, Amount, Category, TransactionDate) pour :
- Compter les enregistrements valides.
- Calculer le total des montants valides.
- Mesurer la qualité via des Counters Hadoop (header, lignes malformées, montants invalides).

Dataset fourni : `data/transactions.csv` avec 6 lignes valides (TOTAL_RECORDS=6, TOTAL_AMOUNT=770.73), 1 ligne malformée, 1 montant invalide.

## 2. Architecture technique
- Docker mini-cluster : `hadoop-master` (NameNode/YARN) et `hadoop-runner` (client + volumes partagés).
- Config injectée : `core-site.xml` (fs.defaultFS hadoop-master), `hdfs-site.xml` (bind 0.0.0.0).
- Volumes : `data/` monté en /data, `programs/` pour le JAR.
- Java 8 + Hadoop 3.3.4, build Maven avec Shade (jar exécutable).

## 3. Parcours de données
1) L’hôte dépose `data/transactions.csv`.  
2) Dans `hadoop-runner`, copie vers HDFS : `/user/hadoop/input/transactions.csv`.  
3) Le job MapReduce lit depuis HDFS, écrit dans `/user/hadoop/output_profiling`.  
4) Résultat : fichier texte `part-r-00000` avec TOTAL_AMOUNT et TOTAL_RECORDS.

## 4. Logique du code (package `com.tp.profiling`)
### StatsCounters.java
Enum métier des compteurs : HEADER_LINE, MALFORMED_RECORDS, INVALID_AMOUNT_FORMAT, VALID_RECORDS.

### DataProfilerMapper.java
- Ignore les lignes vides.
- Détecte l’entête exact, incrémente HEADER_LINE, loggue le schéma attendu, ne l’émet pas.
- Split CSV (`,` avec `-1`) et valide qu’il y a 4 champs ; sinon MALFORMED_RECORDS + log d’erreur.
- Parse Amount en double ; si échec, INVALID_AMOUNT_FORMAT + log d’erreur.
- Pour chaque ligne valide : incrémente VALID_RECORDS et émet `(STATS, "VALID|<amount>")`.
Raison : valider tôt, limiter le shuffle, tracer qualité via logs + counters.

### DataProfilerReducer.java
- Agrège toutes les valeurs `VALID|amount`.
- Somme en BigDecimal (2 décimales) pour éviter les erreurs binaires.
- Écrit deux lignes : `TOTAL_AMOUNT <somme>` puis `TOTAL_RECORDS <compte>`.

### DataProfilerDriver.java
- Vérifie les arguments (dernier = output, avant-dernier = input, tolère des options génériques Hadoop).
- Configure Job : TextInputFormat/TextOutputFormat, Mapper/Reducer ci-dessus, clés/valeurs Text, 1 reducer.
- Lance `job.waitForCompletion(true)`.

### Tests (JUnit 5)
- AmountParsingTest : parse OK/KO (montant non numérique).
- CsvParsingTest : nombre de champs attendu (4) vs malformé.

## 5. Build et packaging
- Maven Shade plugin : produit `app/target/data-profiler.jar` exécutable (main = DataProfilerDriver).
- Dépendances Hadoop en scope `provided` (déjà présentes dans l’image).
- Java 8 (classfile 52) compatible avec l’image harisekhon/hadoop.

## 6. Commandes clé (run A→Z)
Depuis `hadoop-data-profiling` :
```
docker compose up -d
docker exec -it hadoop-runner bash
HADOOP_USER_NAME=root hdfs dfs -mkdir -p /user/hadoop/input
HADOOP_USER_NAME=root hdfs dfs -chown -R hadoop:hadoop /user/hadoop
hdfs dfs -put -f /data/transactions.csv /user/hadoop/input/transactions.csv
```
Build JAR (hôte) :
```
cd app
mvn -q clean package
cp target/data-profiler.jar ../programs/data-profiler.jar
cd ..
```
Exécution (hôte) :
```
docker exec hadoop-runner hdfs dfs -rm -r -f /user/hadoop/output_profiling
docker exec hadoop-runner hadoop jar /programs/data-profiler.jar \
  com.tp.profiling.DataProfilerDriver /user/hadoop/input /user/hadoop/output_profiling
docker exec hadoop-runner hdfs dfs -cat /user/hadoop/output_profiling/part-r-00000
```

## 7. Résultats attendus / validation
- Sortie HDFS :
```
TOTAL_AMOUNT    770.73
TOTAL_RECORDS   6
```
- Counters (fin de job) : HEADER_LINE=1, MALFORMED_RECORDS=1, INVALID_AMOUNT_FORMAT=1, VALID_RECORDS=6.
- Logs Mapper : détection entête + analyse schéma, erreurs sur ligne malformée et montant non numérique.

## 8. Pourquoi ce design
- Counters + logs : visibilité qualité, traçabilité pédagogique.
- Validation en Mapper : réduit le shuffle, ne propage que les enregistrements propres.
- BigDecimal en Reducer : exactitude financière.
- Shade + scope provided : jar exécutable léger, dépendances Hadoop fournies par l’image.

## 9. Points d’attention
- Supprimer l’output HDFS avant chaque run (`-rm -r -f`).
- Vérifier les droits HDFS (création initiale avec HADOOP_USER_NAME=root puis chown vers hadoop).
- L’image utilise Java 8 : conserver `<maven.compiler.release>8</maven.compiler.release>`.

(ns docs-qa.vectordb
  "A tiny in-memory vector store: load text files, split them into
   sentence-aligned chunks, embed each chunk with OpenAI, and cache the
   embeddings on disk so they are only computed once per chunk."
  (:require [clojure.java.io :as io]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [openai-api.core :as openai]))

(def default-data-dir "data")
(def default-cache-file "embeddings-cache.edn")

(def max-chunk-chars
  "Chunks are built from whole sentences up to roughly this many characters."
  600)

(def min-chunk-chars
  "Chunks shorter than this carry too little context to be worth embedding."
  40)

;;; ── Loading and chunking ───────────────────────────────────────────────────

(defn document-texts-from-dir
  "Return the contents of every .txt or .md file directly inside DIR-PATH,
   sorted by file name."
  [dir-path]
  (->> (.listFiles (io/file dir-path))
       (filter #(and (.isFile ^java.io.File %)
                     (re-find #"(?i)\.(txt|md)$" (.getName ^java.io.File %))))
       (sort-by #(.getName ^java.io.File %))
       (mapv slurp)))

(defn split-sentences
  "Split TEXT into sentences on ., ! or ? followed by whitespace."
  [text]
  (->> (str/split (str/trim (str/replace text #"\s+" " ")) #"(?<=[.!?])\s+")
       (remove str/blank?)))

(defn break-into-chunks
  "Group whole sentences from TEXT into chunks of at most MAX-CHARS characters
   (a single longer sentence becomes its own chunk). Consecutive chunks
   overlap by one sentence so that context spanning a chunk boundary is not
   lost."
  ([text] (break-into-chunks text max-chunk-chars))
  ([text max-chars]
   (loop [sentences (split-sentences text)
          current   []
          chunks    []]
     (if-let [s (first sentences)]
       (let [fits? #(<= (count (str/join " " %)) max-chars)
             candidate (conj current s)]
         (if (or (empty? current) (fits? candidate))
           (recur (rest sentences) candidate chunks)
           ;; close this chunk and start a new one that overlaps by the last
           ;; sentence -- but only when that overlap leaves room for S, so
           ;; every iteration makes progress.
           (let [overlap [(peek current)]]
             (recur sentences
                    (if (fits? (conj overlap s)) overlap [])
                    (conj chunks (str/join " " current))))))
       (cond-> chunks
         (seq current) (conj (str/join " " current)))))))

(defn document-texts-to-chunks [strings]
  (->> strings
       (mapcat break-into-chunks)
       (filter #(> (count %) min-chunk-chars))
       vec))

;;; ── Embedding cache ────────────────────────────────────────────────────────

(defn- read-cache [cache-file]
  (let [f (io/file cache-file)]
    (if (.exists f)
      (let [{:keys [model entries]} (edn/read-string (slurp f))]
        ;; embeddings from a different model are not comparable: discard them
        (if (= model openai/embedding-model) entries {}))
      {})))

(defn- write-cache [cache-file entries]
  (spit cache-file (pr-str {:model openai/embedding-model :entries entries})))

(defn build-index
  "Return a vector of {:text chunk :embedding [...]} for every chunk of the
   documents in DATA-DIR. Embeddings are read from CACHE-FILE when present;
   only new or changed chunks are sent to the OpenAI embeddings API, and the
   cache is rewritten when anything new was computed."
  ([] (build-index default-data-dir default-cache-file))
  ([data-dir cache-file]
   (let [chunks  (document-texts-to-chunks (document-texts-from-dir data-dir))
         cached  (read-cache cache-file)
         missing (remove #(contains? cached %) chunks)
         fresh   (into {} (map (fn [c] [c (vec (openai/embeddings c))])) missing)
         entries (merge (select-keys cached chunks) fresh)]
     (when (seq fresh)
       (write-cache cache-file entries))
     (mapv (fn [c] {:text c :embedding (entries c)}) chunks))))

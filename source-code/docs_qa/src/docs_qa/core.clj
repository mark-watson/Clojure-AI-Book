(ns docs-qa.core
  (:require [clojure.string :as str]
            [openai-api.core :as openai]
            [docs-qa.vectordb :as vectordb])
  (:gen-class))

(def default-top-k
  "Number of best-matching chunks to put in the prompt context."
  5)

(def min-score
  "Chunks scoring below this similarity are never used, even if they are in
   the top k. text-embedding-3-small scores for related text are typically
   well above this value."
  0.2)

(defn best-vector-matches
  "Return the text of the TOP-K chunks in INDEX most similar to QUERY
   (highest score first), joined into a single context string."
  ([index query] (best-vector-matches index query default-top-k))
  ([index query top-k]
   (let [query-embedding (openai/embeddings query)]
     (->> index
          (map (fn [{:keys [text embedding]}]
                 {:text text :score (openai/dot-product query-embedding embedding)}))
          (filter #(>= (:score %) min-score))
          (sort-by :score >)
          (take top-k)
          (map :text)
          (str/join "\n\n")))))

(defn make-prompt [context question]
  (str "Answer the QUESTION using only the following CONTEXT. "
       "If the CONTEXT does not contain the answer, say so.\n\n"
       "CONTEXT:\n" context "\n\nQUESTION: " question))

(defn answer-prompt [prompt]
  (openai/completions prompt))

(defn -main
  []
  (println "Loading text files in ./data/, chunking, and getting OpenAI embeddings (cached in"
           vectordb/default-cache-file ")...")
  (let [index (vectordb/build-index)]
    (println "...done:" (count index) "chunks indexed.")
    (loop []
      (println "Enter a query (empty line to quit):")
      (let [input (read-line)]
        (if (str/blank? input)
          (do
            (println "Done.")
            (shutdown-agents))
          (let [prompt (make-prompt (best-vector-matches index input) input)]
            (println "** PROMPT:" prompt)
            (println (answer-prompt prompt))
            (recur)))))))

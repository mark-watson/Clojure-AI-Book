(ns docs-qa.core-test
  (:require [clojure.test :refer :all]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [docs-qa.core :as core]
            [docs-qa.vectordb :as vectordb]
            [openai-api.core]))

(deftest best-vector-matches-test
  (testing "returns the top-k chunks ordered by similarity"
    (let [index [{:text "low"  :embedding [0.0 1.0]}
                 {:text "high" :embedding [1.0 0.0]}
                 {:text "mid"  :embedding [0.7 0.7]}]]
      (with-redefs [openai-api.core/embeddings (fn [_] [1.0 0.0])]
        (is (= "high\n\nmid" (core/best-vector-matches index "q" 2)))
        ;; "low" scores 0.0, below min-score, so it is never included
        (is (= "high\n\nmid" (core/best-vector-matches index "q" 10)))))))

(deftest chunking-test
  (testing "chunks contain whole sentences, respect the size limit and overlap"
    (let [text   (str/join " " (map #(str "Sentence number " % " is here.") (range 20)))
          chunks (vectordb/break-into-chunks text 100)]
      (is (> (count chunks) 1))
      (is (every? #(<= (count %) 100) chunks))
      (is (every? #(str/ends-with? % ".") chunks))
      ;; no sentence is lost
      (is (every? (fn [i] (some #(str/includes? % (str "number " i " ")) chunks)) (range 20)))
      (is (every? #(re-find #"^Sentence number \d+" %) chunks))
      ;; each chunk starts with the last sentence of the previous chunk
      (doseq [[a b] (partition 2 1 chunks)]
        (is (str/ends-with? a (first (vectordb/split-sentences b)))))))
  (testing "sentences longer than the limit terminate and become their own chunks"
    (let [long-s (str (str/join " " (repeat 30 "word")) ".")
          chunks (vectordb/break-into-chunks (str "Short one. " long-s " " long-s " End.") 100)]
      (is (= ["Short one." long-s long-s "End."] chunks))))
  (testing "a short document is a single chunk"
    (is (= ["One. Two."] (vectordb/break-into-chunks "One.  Two." 100)))))

(deftest build-index-caches-embeddings-test
  (let [tmp   (doto (io/file (System/getProperty "java.io.tmpdir")
                             (str "docs-qa-test-" (System/nanoTime)))
                (.mkdirs))
        data  (doto (io/file tmp "data") (.mkdirs))
        cache (str (io/file tmp "cache.edn"))
        calls (atom 0)]
    (spit (io/file data "a.txt") "Clojure is a Lisp that runs on the JVM and has immutable data.")
    (spit (io/file data "ignore.bin") "not a text document, should be skipped entirely")
    (with-redefs [openai-api.core/embeddings (fn [_] (swap! calls inc) [0.1 0.2])]
      (testing "first build embeds every chunk and writes the cache"
        (let [index (vectordb/build-index (str data) cache)]
          (is (= 1 (count index)))
          (is (= [0.1 0.2] (:embedding (first index))))
          (is (= 1 @calls))
          (is (.exists (io/file cache)))))
      (testing "second build reads from the cache without calling the API"
        (vectordb/build-index (str data) cache)
        (is (= 1 @calls))))))

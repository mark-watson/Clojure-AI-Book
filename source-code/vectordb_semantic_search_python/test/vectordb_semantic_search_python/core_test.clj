(ns vectordb-semantic-search-python.core-test
  (:require [clojure.test :refer :all]
            [vectordb-semantic-search-python.core :as vdb]))

(deftest semantic-search-test
  (testing "ChromaDB document ingestion and semantic similarity search"
    (let [collection "test_clojure_ai_docs"
          docs ["Clojure is a modern Lisp dialect that targets the JVM, CLR, and JavaScript. It features functional programming and immutable data structures."
                "Python is an interpreted, high-level, general-purpose programming language. It is widely used in data science, AI, and machine learning."
                "French onion soup is a soup made from onions, beef stock, and usually served with cheese and bread."
                "Generative adversarial networks (GANs) are a class of machine learning frameworks where two neural networks contest with each other in a game."]
          metadatas [{"type" "programming" "lang" "clojure"}
                     {"type" "programming" "lang" "python"}
                     {"type" "food" "cuisine" "french"}
                     {"type" "ai" "topic" "gan"}]
          ids ["id_clojure" "id_python" "id_soup" "id_gan"]]
      (is (true? (vdb/add-documents! collection docs metadatas ids)))
      (let [nn-results (vdb/query-documents collection "neural network architectures" 1)
            fp-results (vdb/query-documents collection "functional programming language" 1)
            food-results (vdb/query-documents collection "cooking recipes and food" 1)]
        (is (= "id_gan" (:id (first nn-results))))
        (is (= "id_clojure" (:id (first fp-results))))
        (is (= "id_soup" (:id (first food-results))))))))

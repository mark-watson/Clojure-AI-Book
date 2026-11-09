(ns nlp-libpython-spacy.core-test
  (:require [clojure.test :as test]
            [nlp-libpython-spacy.core :as sp]))

(def test-text "John Smith worked for IBM in Mexico last year and earned $1 million in salary and bonuses.")

(test/deftest spacy-nlp-test
  (test/testing "tokenization, POS tagging, and named entity recognition"
    (let [tokens (sp/text->tokens test-text)
          pos-tags (sp/text->pos test-text)
          tokens-and-pos (sp/text->tokens-and-pos test-text)
          entities (set (sp/text->entities test-text))]
      (test/is (= 19 (count tokens)))
      (test/is (= 19 (count pos-tags)))
      (test/is (= 19 (count tokens-and-pos)))
      (test/is (contains? entities ["John Smith" "PERSON"]))
      (test/is (contains? entities ["IBM" "ORG"]))
      (test/is (contains? entities ["Mexico" "GPE"]))))

  (test/testing "question answering over context text"
    (let [res (sp/qa "where does Bill call home?"
                     "Since last year, Bill lives in Seattle. He likes to skateboard.")]
      (test/is (some? res)))))

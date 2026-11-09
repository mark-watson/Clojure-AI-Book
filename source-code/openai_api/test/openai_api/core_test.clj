(ns openai-api.core-test
  (:require [clojure.test :refer :all]
            [openai-api.core :refer :all]))

(def some-text
  "Jupiter is the fifth planet from the Sun and the largest in the Solar System. It is a gas giant with a mass one-thousandth that of the Sun, but two-and-a-half times that of all the other planets in the Solar System combined. Jupiter is one of the brightest objects visible to the naked eye in the night sky, and has been known to ancient civilizations since before recorded history. It is named after the Roman god Jupiter.[19] When viewed from Earth, Jupiter can be bright enough for its reflected light to cast visible shadows,[20] and is on average the third-brightest natural object in the night sky after the Moon and Venus.")

(deftest completions-test
  (testing "OpenAI completions API"
    (with-redefs [clj-http.client/post
                  (fn [_ _]
                    {:status 200
                     :body "{\"choices\":[{\"message\":{\"content\":\"He walked to the river and watched the water flow.\"}}]}"})]
      (let [results (openai-api.core/completions "He walked to the river")]
        (is (string? results))
        (is (= "He walked to the river and watched the water flow." results))))))

(deftest summarize-test
  (testing "OpenAI summarize API"
    (with-redefs [clj-http.client/post
                  (fn [_ _]
                    {:status 200
                     :body "{\"choices\":[{\"message\":{\"content\":\"Jupiter is the largest planet in the Solar System.\"}}]}"})]
      (let [results (openai-api.core/summarize some-text)]
        (is (string? results))
        (is (= "Jupiter is the largest planet in the Solar System." results))))))

(deftest question-answering-test
  (testing "OpenAI question-answering API"
    (with-redefs [clj-http.client/post
                  (fn [_ _]
                    {:status 200
                     :body "{\"choices\":[{\"message\":{\"content\":\"The Valley of the Kings is in Egypt.\"}}]}"})]
      (let [results (openai-api.core/answer-question "Where is the Valley of Kings?")]
        (is (= "The Valley of the Kings is in Egypt." results))))))

(deftest embeddings-and-dot-product-test
  (testing "OpenAI embeddings and dot-product"
    (with-redefs [clj-http.client/post
                  (fn [_ _]
                    {:status 200
                     :body "{\"data\":[{\"embedding\":[0.5,0.5,0.5,0.5]}]}"})]
      (let [emb (openai-api.core/embeddings "Hello world")]
        (is (= [0.5 0.5 0.5 0.5] emb))
        (is (= 1.0 (openai-api.core/dot-product emb emb)))))))

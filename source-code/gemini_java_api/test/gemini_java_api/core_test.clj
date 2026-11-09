(ns gemini-java-api.core-test
  (:require [clojure.test :refer :all]
            [gemini-java-api.core :refer :all]))

(def some-text
  "Jupiter is the fifth planet from the Sun and the largest in the Solar System. It is a gas giant with a mass one-thousandth that of the Sun, but two-and-a-half times that of all the other planets in the Solar System combined. Jupiter is one of the brightest objects visible to the naked eye in the night sky, and has been known to ancient civilizations since before recorded history. It is named after the Roman god Jupiter.[19] When viewed from Earth, Jupiter can be bright enough for its reflected light to cast visible shadows,[20] and is on average the third-brightest natural object in the night sky after the Moon and Venus.")

(deftest completions-test
  (testing "gemini completions API"
    (with-redefs [gemini-java-api.core/generate-content (fn [p] (str "Generated: " p))]
      (let [results (gemini-java-api.core/generate-content "He walked to the river")]
        (is (string? results))
        (is (= "Generated: He walked to the river" results))))))

(deftest summarize-test
  (testing "gemini summarize API"
    (with-redefs [gemini-java-api.core/generate-content (fn [p] (str "Summary of: " (subs p 0 30)))]
      (let [results (gemini-java-api.core/summarize some-text)]
        (is (string? results))
        (is (.startsWith results "Summary of: Summarize the following text:"))))))

(deftest question-answering-test
  (testing "gemini question-answering API"
    (with-redefs [gemini-java-api.core/generate-content (fn [_] "The Valley of the Kings is in Egypt.")]
      (let [results (gemini-java-api.core/generate-content "Where is the Valley of Kings?")]
        (is (= "The Valley of the Kings is in Egypt." results))))))

(deftest completions-with-search-test
  (testing "gemini completions with search"
    (with-redefs [gemini-java-api.core/generate-content-with-search (fn [_] "Grounded search answer")]
      (let [results (gemini-java-api.core/generate-content-with-search
                     "What sci-fi movies are playing in Harkins 16 in Flagstaff today?")]
        (is (= "Grounded search answer" results))))))

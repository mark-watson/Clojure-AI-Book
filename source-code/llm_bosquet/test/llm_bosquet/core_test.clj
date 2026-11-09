(ns llm-bosquet.core-test
  (:require [clojure.test :refer :all]
            [bosquet.llm.generator :as gen]
            [llm-bosquet.core :refer [ollama-generate]]))

(deftest test-ollama-generate
  (testing "ollama-generate function"
    (with-redefs [gen/generate
                  (fn [_ {:keys [question]}]
                    {:question question
                     :bosquet/completions {:answer "Approximately 628 million km at closest approach."
                                           :test "Yes, this is a reasonable estimate."}})]
      (let [prompt "What is the distance from the Moon to Io?"
            response (ollama-generate prompt)
            answer (get-in response [:bosquet/completions :answer])]
        (is (string? answer))
        (is (seq answer))))))

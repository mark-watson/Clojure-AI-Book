(ns moonshot-api.core-test
  (:require [clojure.test :refer :all]
            [moonshot-api.core :refer :all]))

(deftest completions-test
  (testing "Moonshot completions API"
    (with-redefs [moonshot-api.core/moonshot-api-key "test-key"
                  clj-http.client/post
                  (fn [_ _]
                    {:status 200
                     :body "{\"choices\":[{\"message\":{\"content\":\"He walked to the river at dawn.\"}}]}"})]
      (let [results (moonshot-api.core/completions
                     "Write a story starting with the text: He walked to the river")]
        (is (= "He walked to the river at dawn." results))))))

(deftest search-test
  (testing "Moonshot completions with search API and tool_calls loop"
    (let [call-count (atom 0)]
      (with-redefs [moonshot-api.core/moonshot-api-key "test-key"
                    clj-http.client/post
                    (fn [_ _]
                      (if (= 1 (swap! call-count inc))
                        {:status 200
                         :body "{\"choices\":[{\"finish_reason\":\"tool_calls\",\"message\":{\"role\":\"assistant\",\"tool_calls\":[{\"id\":\"tc1\",\"function\":{\"name\":\"$web_search\",\"arguments\":\"{\\\"query\\\":\\\"Flagstaff weather\\\"}\"}}]}}]}"}
                        {:status 200
                         :body "{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"It is 65F and clear in Flagstaff, Arizona.\"}}]}"}))]
        (let [results (moonshot-api.core/search "Current weather in Flagstaff Arizona")]
          (is (= "It is 65F and clear in Flagstaff, Arizona." results))
          (is (= 2 @call-count)))))))

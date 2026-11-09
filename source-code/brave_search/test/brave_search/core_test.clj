(ns brave-search.core-test
  (:require [clojure.test :refer :all]
            [brave-search.core :refer :all]))

(deftest search-test
  (testing "Brave search API parses web search results"
    (with-redefs [clj-http.client/get
                  (fn [_ _]
                    {:status 200
                     :body "{\"web\":{\"results\":[{\"title\":\"Visit Sedona\",\"url\":\"https://visitsedona.com\",\"description\":\"Red rock country in Arizona\"}]}}"})]
      (let [results (brave-search "Sedona Arizona")]
        (is (= [["Visit Sedona"
                 "https://visitsedona.com"
                 "Red rock country in Arizona"]]
               results))))))

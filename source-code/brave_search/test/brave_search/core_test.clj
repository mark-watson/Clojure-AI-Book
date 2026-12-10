(ns brave-search.core-test
  (:require [clojure.test :refer :all]
            [brave-search.core :refer :all]))

(deftest search-test
  (testing "Brave search API parses web search results"
    (with-redefs [brave-search.core/api-key (constantly "test-key")
                  clj-http.client/get
                  (fn [_ _]
                    {:status 200
                     :body "{\"web\":{\"results\":[{\"title\":\"Visit Sedona\",\"url\":\"https://visitsedona.com\",\"description\":\"Red rock country in Arizona\"}]}}"})]
      (let [results (brave-search "Sedona Arizona")]
        (is (= [["Visit Sedona"
                 "https://visitsedona.com"
                 "Red rock country in Arizona"]]
               results))))))

(deftest error-handling-test
  (testing "missing API key throws"
    (with-redefs [brave-search.core/api-key (constantly nil)]
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"BRAVE_SEARCH_API_KEY"
                            (brave-search "x")))))
  (testing "non-2xx status throws ex-info with status and body"
    (with-redefs [brave-search.core/api-key (constantly "k")
                  clj-http.client/get (fn [_ _] {:status 422 :body "bad"})]
      (let [e (try (brave-search "x") nil (catch clojure.lang.ExceptionInfo e e))]
        (is (= 422 (:status (ex-data e))))
        (is (= "bad" (:body (ex-data e))))))))

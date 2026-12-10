(ns brave-search.core
  (:require [clj-http.client :as client]
            [clojure.data.json :as json]))

;; define the environment variable "BRAVE_SEARCH_API_KEY" with the value of your Brave search API key

(defn api-key [] (System/getenv "BRAVE_SEARCH_API_KEY"))

(def endpoint "https://api.search.brave.com/res/v1/web/search")

(defn brave-search
  "Search the web with the Brave Search API. Returns a vector of
   [title url description] vectors. Throws ExceptionInfo if the API key is
   not set or the API returns a non-2xx status (ex-data has :status, :body)."
  [query]
  (let [subscription-key (api-key)]
    (when (empty? subscription-key)
      (throw (ex-info "BRAVE_SEARCH_API_KEY environment variable not set" {})))
    (let [response (client/get endpoint {:headers {"X-Subscription-Token" subscription-key
                                                   "Accept" "application/json"}
                                         :query-params {:q query}
                                         :socket-timeout 30000
                                         :connection-timeout 10000
                                         :throw-exceptions false})]
      (when-not (client/success? response)
        (throw (ex-info (str "Brave Search API error: HTTP " (:status response))
                        {:status (:status response)
                         :body   (:body response)})))
      ;; Create a vector of vectors containing title, URL, and description
      (mapv (fn [result]
              [(:title result)
               (:url result)
               (:description result)])
            (get-in (json/read-str (:body response) :key-fn keyword) [:web :results])))))

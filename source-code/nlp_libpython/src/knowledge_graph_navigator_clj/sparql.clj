(ns knowledge-graph-navigator-clj.sparql
  (:require [clj-http.client :as client]
            [clojure.stacktrace]
            [clojure.data.csv :as csv])
  (:import [java.net URLEncoder]))

;; Copied from https://github.com/mark-watson/clj-sparql

(defn dbpedia [sparql-query]
  (let [q (str "https://dbpedia.org/sparql?output=csv&query="
               (URLEncoder/encode sparql-query "UTF-8"))
        response (client/get q)
        body (:body response)]
    (csv/read-csv body)))

(defn -main
  "SPARQL example"
  [& _]
  (println (dbpedia "select * { ?s ?p ?o } limit 4"))
  (shutdown-agents))

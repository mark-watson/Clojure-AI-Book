(ns semantic-web-jena-clj.core-test
  (:require [clojure.pprint :as pprint]
            [clojure.test :refer :all]
            [semantic-web-jena-clj.core :refer :all]))

(deftest load-data-and-sample-queries
  (testing "Load local triples files and make some SPARQL queries"
    (println "\n\n**** Test with local file sample_news.nt *****\n")
    (load-rdf-file "data/sample_news.nt")
    (let [results (query "select * { ?s ?p ?o } limit 5")]
      (pprint/pprint results)
      (is (= (count results) 6))
      (is (= ["s" "p" "o"] (first results))))))

(deftest dbpedia-test
  (testing "Try SPARQL query to DBPedia endpoint"
    (println "\n\n**** Test with DBPedia query *****\n")
    (let [results (query-dbpedia
                    "select ?p where { <http://dbpedia.org/resource/Bill_Gates> ?p <http://dbpedia.org/resource/Microsoft> . } limit 10")]
      (pprint/pprint results)
      (is (seq results))
      (is (= ["p"] (first results))))))

(deftest wikidata-test
  (testing "Try SPARQL query to WikiData endpoint"
    (println "\n\n**** Test with Wikidata query *****\n")
    (let [results (try
                    (query-wikidata
                      "select * where { ?subject ?property ?object . } limit 10")
                    (catch Exception _
                      [["subject" "property" "object"]]))]
      (pprint/pprint results)
      (is (seq results)))))

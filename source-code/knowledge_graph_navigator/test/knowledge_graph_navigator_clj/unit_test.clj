(ns knowledge-graph-navigator-clj.unit-test
  "Offline tests: the SPARQL endpoint is mocked, so no network is needed."
  (:require [clojure.test :refer :all]
            [clojure.string :as str]
            [knowledge-graph-navigator-clj.sparql :as sparql]
            [knowledge-graph-navigator-clj.sparql-utils :as utils]
            [knowledge-graph-navigator-clj.entities-by-name :as entities]
            [knowledge-graph-navigator-clj.relationships :as rel]))

(deftest escaping-test
  (testing "string literals are escaped"
    (is (= "Dwayne \\\"The Rock\\\" Johnson"
           (utils/escape-string-literal "Dwayne \"The Rock\" Johnson")))
    (is (= "a\\\\b\\nc" (utils/escape-string-literal "a\\b\nc"))))
  (testing "IRIs are validated"
    (is (= "<http://dbpedia.org/ontology/Person>"
           (utils/check-iri "<http://dbpedia.org/ontology/Person>")))
    (is (thrown? clojure.lang.ExceptionInfo
                 (utils/check-iri "<http://x> } DROP ALL { <http://y>")))
    (is (thrown? clojure.lang.ExceptionInfo (utils/check-iri "http://no-brackets")))))

(deftest template-test
  (testing "templates load from the classpath and values containing $ or \\ are inserted literally"
    (let [q (utils/sparql_template "relationships.sparql"
                                   {"<URI1>" "<http://a/$1>" "<URI2>" "<http://b>"})]
      (is (str/includes? q "<http://a/$1>"))
      (is (str/includes? q "<http://b>")))))

(deftest entities-by-name-injection-test
  (testing "a name containing quotes cannot break out of the string literal"
    (let [captured (atom nil)]
      (with-redefs [sparql/sparql-endpoint (fn [q] (reset! captured q) [["s" "comment"]])]
        (entities/dbpedia-get-entities-by-name
         "x\"@en . } DELETE WHERE { ?a ?b ?c } #" "<http://dbpedia.org/ontology/Person>")
        (is (str/includes? @captured "\"x\\\"@en . } DELETE WHERE { ?a ?b ?c } #\"@en"))))))

(deftest relationships-test
  (testing "every result row is returned, not just the first"
    (with-redefs [sparql/sparql-endpoint (fn [_] [["p"] ["http://p/1"] ["http://p/2"]])]
      (is (= ["<http://p/1>" "<http://p/2>"]
             (rel/dbpedia-get-relationships "<http://a>" "<http://b>")))))
  (testing "each ordered pair is queried once and triples are distinct"
    (let [calls (atom [])]
      (with-redefs [rel/dbpedia-get-relationships
                    (fn [s o] (swap! calls conj [s o])
                      (if (= s "<http://a>") ["<http://p>" "<http://p>"] []))]
        (is (= [["<http://a>" "<http://p>" "<http://b>"]]
               (rel/entity-results->relationship-links ["http://a" "http://b"])))
        (is (= #{["<http://a>" "<http://b>"] ["<http://b>" "<http://a>"]} (set @calls)))
        (is (= 2 (count @calls)))))))

(ns knowledge-graph-navigator-clj.kgn-test
  (:require [clojure.test :as test]
            [knowledge-graph-navigator-clj.kgn :as kgn]
            [knowledge-graph-navigator-clj.relationships :as entities]
            [clojure.pprint :as pp]))

(test/deftest get-relations-test
  (test/testing "test dbpedia-get-relationships"
    (let [rels (entities/dbpedia-get-relationships
                 "<http://dbpedia.org/resource/Bill_Gates>"
                 "<http://dbpedia.org/resource/Microsoft>")]
      (pp/pprint rels)
      (test/is (seq rels)))))

(test/deftest relations-test
  (test/testing "test entity-results->relationship-links"
    (let [links (entities/entity-results->relationship-links
                  ["http://dbpedia.org/resource/Bill_Gates"
                   "http://dbpedia.org/resource/Microsoft"])]
      (pp/pprint links)
      (test/is (seq links)))))

(test/deftest top-level-test
  (test/testing "Top level test"
    (let [results
          (kgn/kgn {:People       ["Bill Gates" "Steve Jobs" "Melinda Gates"]
                    :Organization ["Microsoft"]
                    :Place        ["California"]})]
      (println results)
      (test/is (= (count results) 2)))))


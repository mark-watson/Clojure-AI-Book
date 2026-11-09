(ns simple-rdf-sparql.core-test
  (:require [clojure.test :refer :all]
            [simple-rdf-sparql.core :refer :all]))

(deftest datastore-and-sparql-test
  (testing "Add, remove, and query RDF triples"
    (reset! *rdf-store* [])
    (add-triple "John" "age" "30")
    (add-triple "John" "likes" "pizza")
    (add-triple "Mary" "age" "25")
    (is (= 3 (count @*rdf-store*)))
    (is (= [(->Triple "John" "age" "30")]
           (vec (query-triples "John" "age" nil))))
    (remove-triple "John" "age" "30")
    (is (= 2 (count @*rdf-store*))))

  (testing "Parse and execute SPARQL SELECT queries"
    (reset! *rdf-store* [])
    (add-triple "John" "age" "30")
    (add-triple "John" "likes" "pizza")
    (add-triple "Mary" "age" "25")
    (add-triple "Mary" "likes" "sushi")
    (let [query "select ?s ?o where { ?s likes ?o }"
          parsed (parse-sparql-query query)
          results (set (execute-sparql-query query))]
      (is (= ["?s" "?o"] (:select-vars parsed)))
      (is (= [["?s" "likes" "?o"]] (:where-patterns parsed)))
      (is (= #{{"?s" "John" "?o" "pizza"}
               {"?s" "Mary" "?o" "sushi"}}
             results)))
    (let [multi-query "select * where { ?name age ?age . ?name likes pizza }"
          results (vec (execute-sparql-query multi-query))]
      (is (= [{"?name" "John" "?age" "30"}] results)))))



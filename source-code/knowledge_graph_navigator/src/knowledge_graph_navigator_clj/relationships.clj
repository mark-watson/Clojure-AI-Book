(ns knowledge-graph-navigator-clj.relationships
  (:require [knowledge-graph-navigator-clj.sparql :as sparql]) ;; for non-cached
  (:require [knowledge-graph-navigator-clj.sparql-utils :as utils])
  (:require [clojure.pprint :as pp])
  (:require clojure.string))

(defn- bracket [uri] (str "<" uri ">"))

(defn dbpedia-get-relationships
  "Return the properties (as <...> IRIs) that link subject S-URI to object
   O-URI. Both arguments are IRIs in <...> form."
  [s-uri o-uri]
  (let [query
        (utils/sparql_template
          "relationships.sparql"
          {"<URI1>" (utils/check-iri s-uri) "<URI2>" (utils/check-iri o-uri)})
        results (sparql/sparql-endpoint query)]
    ;; results = (header-row row1 row2 ...); each row holds one ?p value
    (map (comp bracket first) (rest results))))

(defn entity-results->relationship-links
  "Given URIS-NO-BRACKETS (entity URIs without <>), return the distinct
   [subject property object] triples linking any two of them, querying each
   ordered pair of entities exactly once."
  [uris-no-brackets]
  (let [uris (distinct (map bracket uris-no-brackets))]
    (vec
     (distinct
      (for [e1 uris
            e2 uris
            :when (not= e1 e2)
            p (dbpedia-get-relationships e1 e2)]
        [e1 p e2])))))

(defn -main
  "dev/test entity relationships code"
  [& _]
  (println "Testing entity-results->relationship-links")
  (pp/pprint (entity-results->relationship-links ["http://dbpedia.org/resource/Bill_Gates" "http://dbpedia.org/resource/Microsoft"]))
  (shutdown-agents))


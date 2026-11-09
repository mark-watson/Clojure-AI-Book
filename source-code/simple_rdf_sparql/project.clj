(defproject simple-rdf-sparql "0.1.0-SNAPSHOT"
  :description "In-memory RDF datastore and simple SPARQL query engine in pure Clojure"
  :url "https://markwatson.com"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.12.6"]]
  :repl-options {:init-ns simple-rdf-sparql.core}
  :main simple-rdf-sparql.core)

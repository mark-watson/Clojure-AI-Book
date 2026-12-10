(ns knowledge-graph-navigator-clj.sparql-utils
  (:require [clojure.java.io :as io]
            [clojure.string :as str]))

(defn escape-string-literal
  "Escape S for safe use inside a double-quoted SPARQL string literal, so a
   value such as `Dwayne \"The Rock\" Johnson` cannot terminate the literal
   and inject extra SPARQL."
  [s]
  (-> (str s)
      (str/replace "\\" "\\\\")
      (str/replace "\"" "\\\"")
      (str/replace "\n" "\\n")
      (str/replace "\r" "\\r")))

(defn check-iri
  "Return IRI (in <...> form) unchanged if it is a well-formed IRI reference,
   else throw. Characters that are illegal in SPARQL IRIs (including > and
   whitespace) could otherwise be used to break out of the IRI."
  [iri]
  (if (and (string? iri) (re-matches #"<[^<>\"{}|^`\\\s]*>" iri))
    iri
    (throw (ex-info "Invalid IRI for SPARQL query" {:iri iri}))))

(defn sparql_template
  "Load the SPARQL template TEMPLATE-NAME from the classpath (resources/) and
   perform variable substitutions. Callers are responsible for escaping
   substituted values (see escape-string-literal and check-iri)."
  [template-name substitution-map]
  (let [resource (or (io/resource template-name)
                     (throw (ex-info "SPARQL template not found on classpath"
                                     {:template template-name})))
        template-as-string (slurp resource)]
    (str/replace
      template-as-string
      (re-pattern
        ; create a regex pattern of quoted replacements separated by |:
        ; code derived from a stackoverflow example by user bmillare
        (str/join "|" (map #(java.util.regex.Pattern/quote %)
                           (keys substitution-map))))
      ;; a function replacement inserts values literally ($ and \ are not
      ;; treated as regex group references)
      (fn [match] (get substitution-map match)))))

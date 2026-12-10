;; Generic clojure.test runner for the book examples.
;;
;; Run from inside an example directory:
;;   clojure -M ../run_tests.clj            # every namespace under test/
;;   clojure -M ../run_tests.clj unit-test  # only namespaces matching a regex
;;
;; Exits with status 1 if any test fails or errors.
(require '[clojure.test :as t]
         '[clojure.java.io :as io])

(let [pattern (re-pattern (or (first *command-line-args*) ".*"))
      nss     (->> (file-seq (io/file "test"))
                   (filter #(.endsWith (.getName ^java.io.File %) ".clj"))
                   (keep #(second (re-find #"\(ns\s+([^\s\)]+)" (slurp %))))
                   (filter #(re-find pattern %))
                   (map symbol)
                   sort)]
  (when (empty? nss)
    (println "No test namespaces found matching" (str pattern))
    (System/exit 1))
  (apply require nss)
  (let [{:keys [fail error]} (apply t/run-tests nss)]
    (shutdown-agents)
    (System/exit (if (zero? (+ fail error)) 0 1))))

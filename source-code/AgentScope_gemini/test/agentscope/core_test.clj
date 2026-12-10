(ns agentscope.core-test
  (:require [clojure.test :refer :all]
            [clojure.string :as str]
            [agentscope.tools :as tools])
  (:import [io.agentscope.core.tool ToolCallParam]))

(defn- call-tool [tool input-map]
  (let [param (-> (ToolCallParam/builder)
                  (.input input-map)
                  (.build))
        block (.block (.callAsync tool param))]
    (.getText (first (.getOutput block)))))

(deftest agent-tools-test
  (testing "weather-tool metadata and execution"
    (let [t (tools/weather-tool)]
      (is (= "getWeather" (.getName t)))
      (is (= ["city"] (get (.getParameters t) "required")))
      (is (= "Tokyo weather: Sunny, 25°C"
             (call-tool t {"city" "Tokyo"})))))

  (testing "math-eval-tool uses standard operator precedence"
    (let [t (tools/math-eval-tool)]
      (is (= "math-eval" (.getName t)))
      (is (= "14" (call-tool t {"expression" "2 + 3 * 4"})))
      (is (= "96" (call-tool t {"expression" "15 + 27 * 3"})))
      (is (= "20" (call-tool t {"expression" "(2 + 3) * 4"})))
      (is (= "7" (call-tool t {"expression" "10 - 3"})))
      (is (= "5" (call-tool t {"expression" "20 / 4"})))
      (is (= "3.5" (call-tool t {"expression" "7 / 2"})))
      (is (= "-4" (call-tool t {"expression" "-2 * 2"})))
      (is (= "4.5" (call-tool t {"expression" "1.5 * 3"})))
      (is (str/starts-with? (call-tool t {"expression" "1 / 0"}) "Error"))
      (is (str/starts-with? (call-tool t {"expression" "2 + abc"}) "Error"))
      (is (str/starts-with? (call-tool t {"expression" "(2 + 3"}) "Error"))))

  (testing "list-dir-tool, read-file-tool, and recursive-file-search-tool"
    (let [list-t (tools/list-dir-tool)
          read-t (tools/read-file-tool)
          search-t (tools/recursive-file-search-tool)]
      (is (str/includes? (call-tool list-t {"path" "."}) "project.clj"))
      (is (str/includes? (call-tool read-t {"path" "project.clj" "max_lines" 2}) "defproject"))
      (is (str/includes? (call-tool search-t {"search_string" "tool_use.clj" "start_path" "src"})
                         "tool_use.clj"))))

  (testing "file tools refuse paths outside the project directory"
    (let [list-t (tools/list-dir-tool)
          read-t (tools/read-file-tool)
          search-t (tools/recursive-file-search-tool)]
      (is (str/includes? (call-tool read-t {"path" "../../../../../../etc/hosts"}) "access denied"))
      (is (str/includes? (call-tool read-t {"path" "/etc/hosts"}) "access denied"))
      (is (str/includes? (call-tool list-t {"path" ".."}) "access denied"))
      (is (str/includes? (call-tool search-t {"search_string" "x" "start_path" "/"}) "access denied")))))

(ns agentscope.core-test
  (:require [clojure.test :refer :all]
            [clojure.string :as str]
            [agentscope.tool-use :as tools])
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

  (testing "math-eval-tool left-to-right arithmetic evaluation"
    (let [t (tools/math-eval-tool)]
      (is (= "math-eval" (.getName t)))
      (is (= "126" (call-tool t {"expression" "15 + 27 * 3"})))
      (is (= "5" (call-tool t {"expression" "20 / 4"})))))

  (testing "list-dir-tool, read-file-tool, and recursive-file-search-tool"
    (let [list-t (tools/list-dir-tool)
          read-t (tools/read-file-tool)
          search-t (tools/recursive-file-search-tool)]
      (is (str/includes? (call-tool list-t {"path" "."}) "project.clj"))
      (is (str/includes? (call-tool read-t {"path" "project.clj" "max_lines" 2}) "defproject"))
      (is (str/includes? (call-tool search-t {"search_string" "tool_use.clj" "start_path" "src"})
                         "tool_use.clj")))))

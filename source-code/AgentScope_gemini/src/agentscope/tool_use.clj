(ns agentscope.tool-use
  "Demonstrates AgentScope tool use with five tools:
     - getWeather  – stub weather lookup
     - list_dir    – list files in a directory
     - read_file   – read a file's contents (with optional line limit)
     - recursive-file-search – recursively search for files matching a string
     - math-eval   – evaluate arithmetic expressions (+ - * / and parentheses)

   The tools themselves live in the shared namespace agentscope.tools
   (../AgentScope_common/src/agentscope/tools.clj) so that the Gemini and
   Ollama editions of this example use identical tool code.

   Set the environment variable GEMINI_API_KEY before running:
     export GEMINI_API_KEY=your_key_here
     lein run -m agentscope.tool-use"
  (:require [clojure.string :as str]
            [agentscope.tools :refer [weather-tool list-dir-tool read-file-tool
                                      recursive-file-search-tool math-eval-tool]])
  (:import [io.agentscope.core ReActAgent]
           [io.agentscope.core.message Msg]
           [io.agentscope.core.model GeminiChatModel]
           [io.agentscope.core.tool Toolkit])
  (:gen-class))

(defn -main [& _args]
  (let [api-key (System/getenv "GEMINI_API_KEY")]
    (when (or (nil? api-key) (str/blank? api-key))
      (binding [*out* *err*]
        (println "ERROR: GEMINI_API_KEY environment variable is not set."))
      (System/exit 1))

    ;; Build the Gemini chat model
    (let [model (-> (GeminiChatModel/builder)
                    (.apiKey api-key)
                    (.modelName "gemini-2.5-flash")
                    (.build))

          ;; Register all five tools via the AgentTool interface:
          ;; no @Tool / @ToolParam annotations required.
          toolkit (doto (Toolkit.)
                    (.registerAgentTool (weather-tool))
                    (.registerAgentTool (list-dir-tool))
                    (.registerAgentTool (read-file-tool))
                    (.registerAgentTool (recursive-file-search-tool))
                    (.registerAgentTool (math-eval-tool)))

          ;; Build the ReActAgent with the toolkit attached
          agent (-> (ReActAgent/builder)
                    (.name "AssistantAgent")
                    (.sysPrompt "You are a helpful assistant with tools to look up weather, list directory contents, read files, search for files by name, and evaluate math expressions.")
                    (.model model)
                    (.toolkit toolkit)
                    (.build))

          ;; Example 1: weather – agent calls getWeather for each city
          weather-response (-> (.call agent
                                      (-> (Msg/builder)
                                          (.textContent "What is the weather like in Tokyo and Paris?")
                                          (.build)))
                               (.block))

          ;; Example 2: list the current directory, then show the first 5 lines
          ;;            of every .md file found there
          files-response   (-> (.call agent
                                      (-> (Msg/builder)
                                          (.textContent "List files in the current directory and for each .md markdown file, show me the first 5 lines.")
                                          (.build)))
                               (.block))

          ;; Example 3: recursive file search – find all .clj files
          search-response  (-> (.call agent
                                      (-> (Msg/builder)
                                          (.textContent "Search for all .clj files in the current directory and its subdirectories.")
                                          (.build)))
                               (.block))

          ;; Example 4: math evaluation
          math-response    (-> (.call agent
                                      (-> (Msg/builder)
                                          (.textContent "Calculate the value of:  15 + 27 * 3")
                                          (.build)))
                               (.block))]

      (println "=== Weather Query ===")
      (println (.getTextContent weather-response))
      (println)
      (println "=== Markdown Files Query ===")
      (println (.getTextContent files-response))
      (println)
      (println "=== File Search Query (.clj files) ===")
      (println (.getTextContent search-response))
      (println)
      (println "=== Math Eval Query ===")
      (println (.getTextContent math-response))
      (shutdown-agents))))

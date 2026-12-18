# Book example build helpers.
#
#   make test      fast offline unit tests (HTTP calls are mocked; no API keys,
#                  network services, Python venvs or GUI needed).
#   make test-all  run `lein test` in every example that has tests. Some of
#                  these need API keys, a running Ollama server, network access
#                  to DBpedia, or a Python venv; failures are listed at the end.
#   make clean     remove build output.

# Examples whose whole test suite runs offline with the Clojure CLI.
OFFLINE_EXAMPLES := AgentScope_gemini AgentScope_ollama brave_search chess-game \
                    docs_qa gemini_api in_context_idioms moonshot ollama \
                    openai_api simple_rdf_sparql

TEST_EXAMPLES := $(patsubst %/test/,%,$(wildcard */test/))

.PHONY: test test-all test-kgn-unit clean

test: test-kgn-unit
	@failed=""; \
	for d in $(OFFLINE_EXAMPLES); do \
	  echo "=== $$d"; \
	  (cd $$d && clojure -M ../run_tests.clj) || failed="$$failed $$d"; \
	done; \
	if [ -n "$$failed" ]; then echo "FAILED:$$failed"; exit 1; fi; \
	echo "All offline example tests passed."

# The Knowledge Graph Navigator includes Java helpers (src-java) that the
# Clojure CLI does not compile, so compile them first. Only the mocked unit
# tests run here; kgn_test.clj queries the live DBpedia endpoint.
test-kgn-unit:
	@echo "=== knowledge_graph_navigator (unit tests)"
	cd knowledge_graph_navigator && \
	  mkdir -p target/classes && \
	  javac -nowarn -d target/classes -cp "$$(clojure -Spath)" $$(find src-java -name '*.java') && \
	  clojure -M:java-classes ../run_tests.clj unit-test

test-all:
	cd openai_api && lein install   # docs_qa depends on the openai-api jar
	@failed=""; \
	for d in $(TEST_EXAMPLES); do \
	  echo "=== $$d"; \
	  (cd $$d && lein test) || failed="$$failed $$d"; \
	done; \
	if [ -n "$$failed" ]; then echo "FAILED:$$failed"; exit 1; fi; \
	echo "All example tests passed."

clean:
	rm -rf */target */.cpcache

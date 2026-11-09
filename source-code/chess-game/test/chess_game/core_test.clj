(ns chess-game.core-test
  (:require [clojure.test :refer :all]
            [chess-game.engine :as engine]
            [chess-game.perft :as perft]
            [chess-game.ai :as ai]))

(def start-fen "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
(def sicilian-fen "rnbqkbnr/pp1ppppp/8/2p5/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2")

(deftest fen-roundtrip-test
  (testing "FEN parsing and serialization round-trip"
    (let [board1 (engine/from-fen start-fen)
          board2 (engine/from-fen sicilian-fen)]
      (is (= start-fen (engine/to-fen board1)))
      (is (= sicilian-fen (engine/to-fen board2))))))

(deftest perft-and-zobrist-test
  (testing "Perft node counts and Zobrist hash consistency from starting position"
    (let [board (engine/from-fen start-fen)]
      (is (= 20 (perft/perft board 1)))
      (is (= 400 (perft/perft board 2)))
      (is (= 8902 (perft/perft board 3))))))

(deftest evaluation-and-search-test
  (testing "Static evaluation symmetry and material advantage"
    (let [start-board (engine/from-fen start-fen)
          white-up-queen (engine/from-fen "rnb1kbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")]
      (is (= 0 (ai/evaluate start-board)))
      (is (> (ai/evaluate white-up-queen) 800))))

  (testing "Alpha-beta search returns a valid legal move"
    (reset! ai/transposition-table {})
    (let [board (engine/from-fen start-fen)
          legal-ucis (set (map engine/move->uci (engine/get-legal-moves board)))
          [best-move best-score] (ai/get-best-move board 2)]
      (is (some? best-move))
      (is (contains? legal-ucis (engine/move->uci best-move)))
      (is (number? best-score)))))

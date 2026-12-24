;; 46. underive of one relation throws "already has ... as ancestor" because of another, legal one
(println (clojure-version))
(defn go [f] (try (f) (catch Exception e (str "throws: " (ex-message e)))))
;; first a square is only a shape, later the hierarchy is refined: a square is a rectangle too
(def h (-> (make-hierarchy) (derive ::rectangle ::shape) (derive ::square ::shape) (derive ::square ::rectangle) (derive ::red ::color)))
(println "    parents of ::square:" (parents h ::square))
(println "    (underive h ::red ::color):" (go #(isa? (underive h ::red ::color) ::square ::shape)))
;; ::red ::color has nothing to do with the rest. How often, with random names?
(println "   " (frequencies (for [i (range 2000)] (let [[a b c d e] (repeatedly #(keyword "x" (str (gensym)))) h (-> (make-hierarchy) (derive b c) (derive a c) (derive a b) (derive d e))] (try (underive h d e) :fine (catch Exception _ :throws))))))

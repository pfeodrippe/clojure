(require '[clojure.core.reducers :as r])
(println "clojure" (clojure-version))
(let [bad (atom 0) rnd (java.util.Random. 5) rounds 6000]
  (dotimes [i rounds]
    (let [n (.nextInt rnd 6000) v (vec (range n)) m (zipmap (range (min n 3000)) (range)) sz (inc (.nextInt rnd 700)) sv (subvec v (min n 3))]
      (when-not (and (= (reduce + v) (r/fold sz + + v)) (= v (into [] (r/foldcat v))) (= (filterv odd? (map inc v)) (into [] (r/foldcat (r/filter odd? (r/map inc v)))))
                     (= (reduce + sv) (r/fold sz + + sv)) (= (vec (mapcat #(vector % %) (take 200 v))) (into [] (r/foldcat (r/mapcat #(vector % %) (vec (take 200 v))))))
                     (= (reduce + (vals m)) (r/fold sz + (fn ([] 0) ([a k x] (+ a x))) m)) (= m (r/fold sz (r/monoid into hash-map) assoc m)))
        (swap! bad inc))))
  (println "fold rounds" rounds "| wrong" @bad)
  (println "exception from a fold:" (try (r/fold 10 + (fn ([] 0) ([a x] (if (= x 777) (throw (ex-info "boom" {})) (+ a x)))) (vec (range 2000))) (catch Throwable t [(class t) (ex-message t)])))
  (println "nested fold:" (r/fold 8 + (fn ([] 0) ([a x] (+ a (r/fold 8 + + (vec (range 100)))))) (vec (range 500))) "expected" (* 500 4950)))
(shutdown-agents)

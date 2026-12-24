;; bug 1 every time: both commute functions are running at commit, each under its own ref's write lock, when each reads the other ref
(println (clojure-version))
(def a (ref 1)) (def b (ref 1))
(def both-at-commit (java.util.concurrent.CyclicBarrier. 2))
(defn tx [x y]
  (let [calls (atom 0)] ;; the first call is made in the body, the second at commit
    (fn [] (dosync (commute x (fn [v] (when (= 2 (swap! calls inc)) (.await both-at-commit)) (+ v @y)))) :committed)))
(let [ts [(future ((tx a b))) (future ((tx b a)))]]
  (println "two transactions:" (mapv #(deref % 3000 "HANG") ts) "  another thread reading @a:" (deref (future @a) 1000 "HANG")))
(System/exit 0)

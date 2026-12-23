;; Random transactions on the real STM, checked against what the model proved for its bounds. No injected pauses.
(println "clojure" (clojure-version))
(let [secs (Long/parseLong (first *command-line-args*)) nthreads 4
      stop (+ (System/currentTimeMillis) (* 1000 secs))
      bad (atom {}) fail (fn [k] (swap! bad update k (fnil inc 0)))
      a (ref 0) b (ref 0 :min-history 2) c (ref 0 :max-history 0)        ; always changed together
      n (ref 0) committed (atom 0)                                        ; commuted counter
      x (ref 1) y (ref 1)                                                 ; ensure rule: x + y >= 1
      sink (agent 0 :error-mode :continue) order (vec (repeatedly nthreads #(agent [])))
      run (fn [id] (let [r (java.util.Random. (+ id 77)) seqno (volatile! 0)]
        (while (< (System/currentTimeMillis) stop)
          (case (.nextInt r 7)
            (0 1) (do (dosync (let [va @a] (alter b inc) (alter a inc) (alter c inc) (when-not (= va (dec @a) (dec @b) (dec @c)) (fail :torn-write-tx)) (commute n inc) (send sink inc))) (swap! committed inc))
            2 (let [[p q s] (dosync [@a @b (do (dotimes [_ (.nextInt r 2000)] (Math/sqrt 3)) @c)])] (when-not (= p q s) (fail :torn-snapshot)))
            3 (dosync (let [p @a] (dotimes [_ (.nextInt r 500)] (Math/sqrt 3)) (when-not (= p @c @b @a) (fail :torn-inside-body))))
            4 (dosync (ensure y) (when (= 1 @y) (ref-set x 0)))
            5 (dosync (ensure x) (when (= 1 @x) (ref-set y 0)))
            6 (let [[p q] (dosync [@x @y])] (when (zero? (+ p q)) (fail :ensure-broken)) (dosync (ensure x) (ensure y) (ref-set x 1) (ref-set y 1))
                 (let [k (vswap! seqno inc)] (dosync (commute n + 0) (send (order id) conj k))))))
        @seqno))
      seqs (mapv deref (mapv #(future (run %)) (range nthreads)))]
  (await sink) (apply await order)
  (println "transactions that changed a b c:" @committed "| a b c n:" @a @b @c @n "| sends run:" @sink)
  (when-not (= @committed @a @b @c @n @sink) (fail :count))
  (doseq [i (range nthreads)] (when-not (= @(order i) (range 1 (inc (seqs i)))) (fail :agent-order)))
  (println "ordered sends per thread" seqs "| violations" @bad))
(shutdown-agents)

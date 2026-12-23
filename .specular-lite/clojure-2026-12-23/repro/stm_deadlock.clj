;; No injected pauses. Ordinary-looking transactions that hang for ever at commit.  usage: stm_deadlock.clj [ms of pause between transactions]
(println "clojure" (clojure-version))
(def pause (Long/parseLong (or (first *command-line-args*) "0")))
(defn run-pair [label f g]
  (let [n (java.util.concurrent.atomic.AtomicLongArray. 2) t0 (System/currentTimeMillis)
        go (fn [i h] (doto (Thread. #(while (< (- (System/currentTimeMillis) t0) 20000) (h) (.incrementAndGet n i) (when (pos? pause) (Thread/sleep (long (rand-int (* 2 pause))))))) (.setDaemon true) (.start)))
        ts [(go 0 f) (go 1 g)]]
    (loop [last nil same 0]
      (Thread/sleep 500)
      (let [now [(.get n 0) (.get n 1)]]
        (cond (and (= now last) (= same 8)) (println label "| HANG after" (reduce + now) "transactions; threads" (mapv #(str (.getState ^Thread %)) ts))
              (not-any? #(.isAlive ^Thread %) ts) (println label "| no hang in 20 s," (reduce + now) "transactions")
              :else (recur now (if (= now last) (inc same) 0)))))))
;; 1. two commutes, each function looks at the other ref
(let [users (ref {}) stats (ref {:n 0}) id (atom 0)]
  (run-pair "commute reads the other ref  "
    #(dosync (commute users (fn [u] (assoc u (mod (swap! id inc) 50) (:n @stats)))))
    #(dosync (commute stats (fn [s] (assoc s :n (count @users)))))))
;; 2. plain alter; two validators keep balance <= limit
(let [limit (ref 1000) balance (ref 0)]
  (set-validator! balance (fn [b] (<= b @limit)))
  (set-validator! limit (fn [l] (>= l @balance)))
  (run-pair "validators read the other ref"
    #(dosync (alter balance (fn [b] (mod (inc b) 100))))
    #(dosync (alter limit (fn [l] (+ 1000 (mod (inc l) 100)))))))
;; 3. a lock (a logger, a delay, a lazy seq) taken in the commute function and held elsewhere while the ref is read
(let [r (ref 0) lk (Object.)]
  (run-pair "commute fn takes a monitor   "
    #(dosync (commute r (fn [x] (locking lk (inc x)))))
    #(locking lk @r)))
;; controls
(let [a (ref 0) b (ref 0)]
  (run-pair "control: read outside the fn  " #(dosync (let [y @b] (commute a (fn [x] (mod (+ x y) 9))))) #(dosync (let [x @a] (commute b (fn [y] (mod (+ x y) 9))))))
  (run-pair "control: alter instead        " #(dosync (alter a (fn [x] (mod (+ x @b) 9)))) #(dosync (alter b (fn [y] (mod (+ y @a) 9))))))
(System/exit 0)

(defmacro t [label & body] `(println ~label "=>" (let [f# (future (try (pr-str (do ~@body)) (catch Throwable e# (str "THROWS " (class e#) " " (ex-message e#)))))] (deref f# 5000 "HANG(5s)"))))
;; lazy seq after an exception
(let [n (atom 0) s (filter (fn [x] (if (and (= x 2) (= 1 (swap! n inc))) (throw (Exception. "transient")) true)) (list 1 2 3 4))]
  (t "filter 1st" (vec s)) (t "filter 2nd" (vec s)))
(let [n (atom 0) s (map (fn [x] (if (and (= x 2) (= 1 (swap! n inc))) (throw (Exception. "transient")) x)) (list 1 2 3 4))]
  (t "map 1st" (vec s)) (t "map 2nd" (vec s)))
(let [n (atom 0) s (map (fn [x] (if (and (= x 2) (= 1 (swap! n inc))) (throw (Exception. "transient")) x)) (vec (range 1 5)))]
  (t "map chunked 1st" (vec s)) (t "map chunked 2nd" (vec s)))
(let [n (atom 0) s (lazy-seq (if (= 1 (swap! n inc)) 5 [1 2]))]
  (t "lazy-seq 5 1st" (vec s)) (t "2nd" (vec s)))
(let [n (atom 0) s (lazy-seq (lazy-seq (if (= 1 (swap! n inc)) (throw (Exception. "transient")) [1 2])))]
  (t "nested lazy 1st" (vec s)) (t "2nd" (vec s)))
(let [n (atom 0) s (concat [1 2] (lazy-seq (if (= 1 (swap! n inc)) (throw (Exception. "transient")) [3 4])))]
  (t "concat 1st" (vec s)) (t "2nd" (vec s)))
(let [n (atom 0) s (sequence (map (fn [x] (if (and (= x 2) (= 1 (swap! n inc))) (throw (Exception. "transient")) x))) (range 1 5))]
  (t "sequence 1st" (vec s)) (t "2nd" (vec s)))
(let [n (atom 0) s (iterate (fn [x] (if (and (= x 2) (= 1 (swap! n inc))) (throw (Exception. "transient")) (inc x))) 0)]
  (t "iterate 1st" (vec (take 5 s))) (t "2nd" (vec (take 5 s))))
;; seque
(t "seque exception" (vec (seque (map (fn [x] (if (= x 3) (throw (Exception. "boom")) x)) (apply list (range 6))))))
(t "seque assertion error" (vec (seque (map (fn [x] (assert (not= x 3)) x) (apply list (range 6))))))
;; watch throws loses sends
(let [r (ref 0) a (agent 0)]
  (add-watch r :w (fn [& _] (throw (Exception. "watch"))))
  (t "dosync with throwing watch" (dosync (alter r inc) (send a inc)))
  (Thread/sleep 200) (println "ref" @r "agent" @a))
;; delay poisoned by a retry
(let [a (ref 0 :min-history 0 :max-history 0) d (delay @a) tries (atom 0)]
  (t "delay in dosync"
     (dosync (when (= 1 (swap! tries inc)) @(future (dosync (alter a inc)))) @d))
  (println "tries" @tries) (t "later force" @d))
;; caller runs
(let [ag (agent 0)] (def ^:dynamic *x* 0)
  (t "send-via caller-runs in binding" (binding [*x* 1] (send-via (reify java.util.concurrent.Executor (execute [_ r] (.run r))) ag inc) *x*)))
;; rejected
(let [ex (java.util.concurrent.ThreadPoolExecutor. 1 1 1 java.util.concurrent.TimeUnit/SECONDS (java.util.concurrent.SynchronousQueue.)) p (promise) a (agent 0) b (agent 0)]
  (send-via ex a (fn [x] @p x)) (send-via ex b inc) (deliver p 1) (Thread/sleep 300)
  (send-via ex b inc) (send b inc) (println "b" @b "error" (agent-error b) "queue" (.getQueueCount b) "await" (await-for 1000 b)))
;; multimethod cache
(defmulti mm :op) (defmethod mm :default [_] nil)
(dotimes [i 100000] (mm {:op (str "op" i)}))
(println "method cache" (count (let [f (doto (.getDeclaredField clojure.lang.MultiFn "methodCache") (.setAccessible true))] (.get f mm))))
(shutdown-agents)

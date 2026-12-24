;; 31. alter-var-root, def and alter-meta! run client code while they hold the monitor of the var; reading the var's
;;     metadata takes the same monitor, and the compiler reads it for every symbol (Var.java:309, AReference.java:26)
(println (clojure-version))
(defn wait [f] (let [t (doto (Thread. ^Runnable (bound-fn* f)) (.setDaemon true) (.start))] (.join t 5000) (if (.isAlive t) (str "HANG at " (first (filter #(re-find #"clojure.lang" (str %)) (.getStackTrace t)))) :ok)))
(def system nil)
(defn start [_] ;; a usual start function: loads the handlers in other threads and waits for them
  (doall (pmap (fn [n] (binding [*ns* (create-ns (symbol (str "app.handler" n)))] (refer 'clojure.core) (eval '(fn [req] (user/handle user/system req))))) (range 4))))
(defn handle [system req] nil)
(def system2 nil)
(println "the same start function called outside alter-var-root                              :" (wait #(let [s (start nil)] (alter-var-root #'system2 (constantly s)))))
(println "(alter-var-root #'system start), start compiles code that mentions `system` in pmap :" (wait #(alter-var-root #'system start)))
(def config 1)
(println "(alter-meta! #'config ...) that reads (meta #'config) in a future                  :" (wait #(alter-meta! #'config (fn [m] (assoc m :n (:ns @(future (meta #'config))))))))
(def a (atom 0)) (def b (atom 0))
(println "two atoms, alter-meta! on each reads the metadata of the other, two threads         :"
  (wait #(let [f (future (dotimes [_ 200000] (alter-meta! a (fn [m] (assoc m :other (:n (meta b))))))) g (future (dotimes [_ 200000] (alter-meta! b (fn [m] (assoc m :other (:n (meta a)))))))] @f @g)))
(def slow 1)
(let [p (promise) t (Thread. #(alter-var-root #'slow (fn [_] (deliver p 1) (Thread/sleep 3000) 2))) _ (.start t) _ @p s (System/nanoTime)]
  (eval '(inc slow)) (println "compiling (inc slow) while another thread is in a 3 s alter-var-root takes" (quot (- (System/nanoTime) s) 1000000) "ms"))
(System/exit 0)

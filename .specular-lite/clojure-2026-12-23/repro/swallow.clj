;; No injected pauses. A transaction body with an ordinary (catch Throwable ...) around one step.
(println "clojure" (clojure-version))
(let [a (ref 0) b (ref 0) caught (atom {}) thrown (atom {}) n 20000 threads 4
      work (fn [] (dotimes [_ n]
                    (try
                      (dosync
                        (try (alter a inc) (catch Throwable t (swap! caught update (.getSimpleName (class t)) (fnil inc 0))))
                        (commute b inc))
                      (catch Throwable t (swap! thrown update (str (.getSimpleName (class t)) ": " (ex-message t)) (fnil inc 0))))))]
  (run! deref (doall (repeatedly threads #(future (work)))))
  (println "a" @a "b" @b "| both should be equal: every committed transaction adds one to each")
  (println "caught inside the body:" @caught)
  (println "thrown out of dosync:" @thrown))
(shutdown-agents)

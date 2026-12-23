(println "clojure" (clojure-version))
(let [r (ref 0) t (Thread. #(dosync (ensure r) (println "history count" (ref-history-count r))))]
  (.setDaemon t true) (.start t) (.join t 5000)
  (println "after 5 s the thread is" (str (.getState t)) "at" (->> (.getStackTrace t) (map str) (filter #(re-find #"clojure.lang.Ref|WriteLock" %)) (take 2)))
  (let [w (doto (Thread. #(do (try (dosync (ref-set r 1)) (catch Throwable t (println "writer:" (ex-message t)))) )) (.setDaemon true) (.start))]
    (.join w 5000) (println "another transaction that writes the ref, after 5 s:" (str (.getState w)))))
(System/exit 0)

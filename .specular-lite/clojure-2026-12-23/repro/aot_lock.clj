;; 35. requiring-resolve takes REQUIRE_LOCK and then loads; loading a compiled namespace takes the JVM's class
;;     initialization lock of its __init class and may then call requiring-resolve: two locks in both orders (core.clj:6357)
(println (clojure-version) (first *command-line-args*))
(when (= "aot" (first *command-line-args*))
  (let [d (java.io.File. (System/getProperty "aot.dir"))] (.mkdirs d)
    (binding [*compile-path* (str d)] (run! compile '[aotlock.config aotlock.server aotlock.plugin])))
  (System/exit 0))
(println "    classes loaded from" (if (.getResource (clojure.lang.RT/baseLoader) "aotlock/server__init.class") "compiled files" "source"))
(let [a (future (require 'aotlock.config) :ok)
      b (future (Thread/sleep 100) (try ((requiring-resolve 'aotlock.server/start)) (catch Throwable t (ex-message (or (ex-cause t) t)))))]
  (println "    (require 'aotlock.config):" (deref a 6000 "HANG") "   ((requiring-resolve 'aotlock.server/start)):" (deref b 1000 "HANG")))
(System/exit 0)

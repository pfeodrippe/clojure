;; No injected pauses, the real `clojure` CLI and the real tools.deps. A local file:// Maven repository, a fresh local cache.
(require '[clojure.repl.deps :as d] '[clojure.java.basis.impl :as bi] '[clojure.string :as str])
(let [[repo cache n] *command-line-args*
      basis {:libs {} :mvn/repos {"local" {:url (str "file://" repo)} "central" nil "clojars" nil} :mvn/local-repo cache}
      cl (clojure.lang.DynamicClassLoader. (.getContextClassLoader (Thread/currentThread)))]
  (println "clojure" (clojure-version) "| dependencies" n)
  (.setContextClassLoader (Thread/currentThread) cl)
  (spit (str cache "-basis.edn") (pr-str basis))
  (System/setProperty "clojure.basis" (str cache "-basis.edn"))
  (let [t0 (System/nanoTime)
        me (Thread/currentThread)
        f (future (.setContextClassLoader (Thread/currentThread) cl)
                  (binding [*repl* true *data-readers* {}] (count (d/add-libs {(symbol "com.example.quite.ordinary.group" (str "app-" n)) {:mvn/version "1.0.0"}}))))
        r (try (deref f 90000 :HANG) (catch Exception e (str "error " (subs (str (ex-message e)) 0 (min 300 (count (ex-message e)))))))]
    (println "add-libs returned" r "after" (quot (- (System/nanoTime) t0) 1000000) "ms")
    (when (= r :HANG)
      (doseq [[^Thread t st] (Thread/getAllStackTraces) :when (some #(str/includes? (str %) "invoke_tool") st)]
        (println "REPL thread is at:" (str/join " <- " (map str (take 40 (filter #(re-find #"slurp|invoke_tool|add_libs" (str %)) st))))))
      (doseq [^ProcessHandle p (iterator-seq (.iterator (.descendants (ProcessHandle/current))))]
        (println "child still alive:" (.pid p) (let [c (str (.orElse (.command (.info p)) "?"))] c))
        (when (some-> (System/getProperty "jstack") seq)
          (println (->> (:out ((requiring-resolve 'clojure.java.shell/sh) (System/getProperty "jstack") (str (.pid p)))) str/split-lines
                        (filter #(re-find #"FileOutputStream.write|ConsoleListener|io/print|printerrln" %)) (take 6) (str/join "\n")))))
      (doseq [^ProcessHandle p (iterator-seq (.iterator (.descendants (ProcessHandle/current))))] (.destroyForcibly p)))))
(System/exit 0)

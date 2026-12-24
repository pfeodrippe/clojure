;; 28. clojure.edn cannot read a tag that starts with a character above 255; CLJ-2623 fixed only LispReader
(println (clojure-version))
(defmacro t [form] `(println (pr-str '~form) "=>" (try (pr-str ~form) (catch Throwable e# (str e#)))))
(t (clojure.edn/read-string {:readers {'é inc}} "#é 1"))
(t (clojure.edn/read-string {:readers {'λ inc}} "#λ 1"))
(t (clojure.edn/read-string {:default tagged-literal} "#日本/x 1"))
(t (binding [*data-readers* {'λ inc}] (read-string "#λ 1")))

(ns aotlock.settings)
(Thread/sleep 300) ; reads some files
(def handler (requiring-resolve 'aotlock.plugin/handler)) ; optional part, loaded when this namespace is loaded

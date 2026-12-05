package main

import (
 "os"
 "time"
)

// Android may kill the Java process without running service cleanup.
func init() {
 if os.Getenv("NEXORA_CHILD_PROCESS") != "1" { return }
 parent := os.Getppid()
 go func() {
  for range time.Tick(time.Second) {
   if os.Getppid() != parent { os.Exit(0) }
  }
 }()
}

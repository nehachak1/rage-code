package apps.ul2026app111

import cs214.webapp.*
import ujson.Value
import scala.util.Try
import scala.util.Success

object Wire extends AppWire[Event, View] {

  override object eventFormat extends WireFormat[Event] {

    override def decode(json: Value): Try[Unit] = Success(())

    override def encode(t: Event): Value = ujson.Obj()

  }

  override object viewFormat extends WireFormat[View] {

    override def decode(json: Value): Try[Unit] = Success(())

    override def encode(t: View): Value = ujson.Obj()

  } 
}
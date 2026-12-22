package nl.gn0s1s.baggage

import scala.util._

import algorithm._
import claim.ClaimsSet._
import codec.JwtCodec._

case class JsonWebToken(encodedHeader: String, encodedPayload: String, encodedSignature: String) {
  override def toString = s"$encodedHeader.$encodedPayload.$encodedSignature"

  def decode: Try[(JoseHeader, ClaimsSet, String)] = {
    for {
      header <- decodeHeader(encodedHeader)
      claims <- decodePayload(encodedPayload)
    } yield (header, claims, encodedSignature)
  }
}

object JsonWebToken {
  def apply(header: JoseHeader, claims: ClaimsSet, secretKey: Key): Try[JsonWebToken] = {
    for {
      encodedHeader    <- encodeHeader(header)
      encodedPayload   <- encodePayload(claims)
      signature        <- header.alg.sign(s"$encodedHeader.$encodedPayload", secretKey)
      encodedSignature <- encodeSignature(signature)
    } yield JsonWebToken(encodedHeader, encodedPayload, encodedSignature)
  }

  def apply(alg: Algorithm, claims: ClaimsSet, secretKey: Key): Try[JsonWebToken] = {
    JsonWebToken(JoseHeader(alg), claims, secretKey)
  }

  def apply(jwtString: String): Try[JsonWebToken] = {
    val parts =
      jwtString.split("\\.", -1) // -1 keeps trailing empty parts, e.g. the empty signature of an unsecured jwt

    if (parts.length == 3 && parts(0).nonEmpty && parts(1).nonEmpty) {
      for {
        _ <- decodeHeader(parts(0))
        _ <- decodePayload(parts(1))
      } yield JsonWebToken(parts(0), parts(1), parts(2))
    } else
      Failure(new IllegalArgumentException(
        "jwt should consist of exactly three parts, of which the header and payload are not empty"
      ))
  }

  def validate(jwtString: String, alg: Algorithm, secretKey: Key): Boolean = {
    for {
      jwt    <- JsonWebToken(jwtString)
      header <- decodeHeader(jwt.encodedHeader)
    } yield header.alg == alg && alg.verify(
      s"${jwt.encodedHeader}.${jwt.encodedPayload}",
      secretKey,
      jwt.encodedSignature
    )
  }.getOrElse(false)
}

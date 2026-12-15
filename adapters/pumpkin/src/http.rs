wit_bindgen::generate!({
    path: "wit",
    world: "http-client",
    generate_all,
});

use wasi::http::types::{
    ErrorCode, Fields, Method, Request, RequestOptions, Response, Scheme, Trailers,
};

fn ready_trailers()
-> wit_bindgen::rt::async_support::FutureReader<Result<Option<Trailers>, ErrorCode>> {
    let (writer, reader) = unsafe {
        wit_bindgen::rt::async_support::future_new(
            || Ok(None),
            <Result<Option<Trailers>, ErrorCode> as wit_future::FuturePayload>::VTABLE,
        )
    };
    drop(writer);
    reader
}

fn ready_ok() -> wit_bindgen::rt::async_support::FutureReader<Result<(), ErrorCode>> {
    let (writer, reader) = unsafe {
        wit_bindgen::rt::async_support::future_new(
            || Ok(()),
            <Result<(), ErrorCode> as wit_future::FuturePayload>::VTABLE,
        )
    };
    drop(writer);
    reader
}

pub async fn request(
    method: Method,
    address: &str,
    token: &str,
    body: &[u8],
    timeout_ms: u64,
) -> Result<(u16, Vec<u8>), String> {
    let url = url::Url::parse(address).map_err(|_| "Invalid HTTP URL".to_string())?;
    let mut header_entries: Vec<(String, Vec<u8>)> = vec![
        ("user-agent".to_string(), b"GeoRestrict/2.2.0 (Pumpkin)".to_vec()),
        ("accept".to_string(), b"application/json".to_vec()),
    ];
    if !token.is_empty() {
        header_entries.push((
            "authorization".to_string(),
            format!("Bearer {token}").into_bytes(),
        ));
        header_entries.push(("x-georestrict-token".to_string(), token.as_bytes().to_vec()));
    }
    if !body.is_empty() {
        header_entries.push((
            "content-type".to_string(),
            b"application/json".to_vec(),
        ));
    }
    let headers = Fields::from_list(&header_entries).map_err(|_| "Invalid header".to_string())?;
    let options = RequestOptions::new();
    let timeout_ns = timeout_ms.saturating_mul(1_000_000);
    let _ = options.set_connect_timeout(Some(timeout_ns));
    let _ = options.set_first_byte_timeout(Some(timeout_ns));
    let _ = options.set_between_bytes_timeout(Some(timeout_ns));
    let (request, _body_tx) = Request::new(headers, None, ready_trailers(), Some(options));
    request
        .set_method(&method)
        .map_err(|_| "Invalid method".to_string())?;
    let scheme = if url.scheme() == "https" {
        Scheme::Https
    } else {
        Scheme::Http
    };
    request
        .set_scheme(Some(&scheme))
        .map_err(|_| "Invalid scheme".to_string())?;
    request
        .set_authority(Some(
            &url[url::Position::BeforeHost..url::Position::AfterPort],
        ))
        .map_err(|_| "Invalid authority".to_string())?;
    request
        .set_path_with_query(Some(
            &url[url::Position::BeforePath..url::Position::AfterQuery],
        ))
        .map_err(|_| "Invalid path".to_string())?;
    let response: Response = wasi::http::client::send(request)
        .await
        .map_err(|_| "HTTP request failed".to_string())?;
    let status = response.get_status_code();
    let (stream, _trailers) = Response::consume_body(response, ready_ok());
    let data = stream.collect().await;
    if data.len() > 65_536 {
        return Err("HTTP response exceeds 64 KiB".into());
    }
    Ok((status, data))
}

pub fn method_get() -> Method {
    Method::Get
}

pub fn method_post() -> Method {
    Method::Post
}
